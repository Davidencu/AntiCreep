"""Antrenează rețeaua neuronală pentru lentile (F15) și o exportă în TensorFlow Lite pentru aplicație.

Datele vin din aplicație (Setări -> Colectare date de antrenare, apoi butoanele de pe scanarea optică):
    data/lens/<sesiune>_<timp>_<i>.png     decupaje cu lentile
    data/other/<sesiune>_<timp>_<i>.png    decupaje cu altceva (becuri, șuruburi, crom, rame...)

Modelul: MobileNetV3-small preantrenat pe ImageNet, adaptat prin transfer learning. Intrarea este un decupaj în tonuri de gri
de 64 x 64 (valori 0..255, ca în aplicație), ieșirea este probabilitatea „lentilă”. Exportul folosește cuantizare INT8 a
greutăților și a calculelor, cu intrare și ieșire float32, ca aplicația să trimită valorile direct.

Împărțirea în antrenare / validare / test se face pe SESIUNI, nu pe imagini: cadrele aceleiași scanări sunt aproape
identice, iar dacă ar ajunge și în antrenare și în test, rezultatul de pe test ar fi prea optimist.

Exemple:
    python train_lens_classifier.py --data data --out out
    python train_lens_classifier.py --data data --out out --install       (copiază modelul în aplicație)
    python train_lens_classifier.py --synthetic --out out_test             (doar verifică scriptul, pe date inventate)
"""
import argparse
import json
import random
import shutil
from pathlib import Path

import numpy as np
from PIL import Image

PATCH_SIZE = 64  # aceeași valoare ca PATCH_SIZE din aplicație (LensPatch.kt)
MODEL_INPUT = 96  # MobileNetV3 primește imaginea mărită la 96 x 96
MIN_LENS_PROBABILITY = 0.15  # aceeași valoare ca MIN_LENS_PROBABILITY din aplicație (LensPatch.kt)
LABELS = {"lens": 1, "other": 0}
APP_ASSET = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "lens_classifier.tflite"


# ---------------------------------------------------------------- date

def load_dataset(data_dir: Path):
    """Întoarce imaginile (N, 64, 64, 1), etichetele (N,) și sesiunea fiecărei imagini."""
    images, labels, sessions = [], [], []
    for folder, label in LABELS.items():
        for path in sorted((data_dir / folder).glob("*.png")):
            img = Image.open(path).convert("L")
            if img.size != (PATCH_SIZE, PATCH_SIZE):
                img = img.resize((PATCH_SIZE, PATCH_SIZE), Image.BILINEAR)
            images.append(np.asarray(img, dtype=np.float32)[..., None])
            labels.append(label)
            sessions.append(path.name.split("_")[0])
    if not images:
        raise SystemExit(f"Nu am găsit imagini în {data_dir}/lens și {data_dir}/other.")
    return np.stack(images), np.array(labels, dtype=np.float32), np.array(sessions)


def split_by_session(sessions: np.ndarray, seed: int, val_share: float = 0.15, test_share: float = 0.15):
    """Împarte sesiunile (nu imaginile) în antrenare, validare și test. Întoarce trei măști booleene."""
    unique = sorted(set(sessions.tolist()))
    if len(unique) < 3:
        raise SystemExit(
            f"Sunt doar {len(unique)} sesiuni. Trebuie cel puțin 3 (ideal 10+), în locuri și cu camere diferite, "
            "ca testul să fie cinstit. Deschideți scanarea optică de mai multe ori când strângeți date."
        )
    random.Random(seed).shuffle(unique)
    n_test = max(1, round(len(unique) * test_share))
    n_val = max(1, round(len(unique) * val_share))
    test, val = set(unique[:n_test]), set(unique[n_test:n_test + n_val])
    is_test = np.isin(sessions, list(test))
    is_val = np.isin(sessions, list(val))
    return ~(is_test | is_val), is_val, is_test


def synthetic_dataset(count: int, seed: int):
    """Date inventate, DOAR pentru verificarea scriptului: „lentilă” = punct rotund pe fond întunecat,
    „altceva” = punct pe fond luminos sau pată alungită. Un model antrenat pe ele nu are voie să ajungă în aplicație."""
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:PATCH_SIZE, 0:PATCH_SIZE]
    images, labels, sessions = [], [], []
    for i in range(count):
        lens = i % 2 == 0
        cx, cy = PATCH_SIZE / 2 + rng.normal(0, 3, 2)
        r = rng.uniform(2.5, 5)
        if lens:
            img = np.full((PATCH_SIZE, PATCH_SIZE), rng.uniform(10, 50))
            img[(xx - cx) ** 2 + (yy - cy) ** 2 <= r * r] = 255
        else:
            img = np.full((PATCH_SIZE, PATCH_SIZE), rng.uniform(150, 220))
            stretch = rng.uniform(2, 4)
            img[((xx - cx) / stretch) ** 2 + (yy - cy) ** 2 <= r * r] = 255
        img = np.clip(img + rng.normal(0, 8, img.shape), 0, 255)
        images.append(img.astype(np.float32)[..., None])
        labels.append(1.0 if lens else 0.0)
        sessions.append(f"s{i % 12}")
    return np.stack(images), np.array(labels, dtype=np.float32), np.array(sessions)


# ---------------------------------------------------------------- model

def build_model(tf):
    inputs = tf.keras.Input((PATCH_SIZE, PATCH_SIZE, 1), name="patch")
    x = tf.keras.layers.Concatenate()([inputs, inputs, inputs])  # MobileNet vrea 3 canale
    x = tf.keras.layers.Resizing(MODEL_INPUT, MODEL_INPUT)(x)
    base = tf.keras.applications.MobileNetV3Small(
        input_shape=(MODEL_INPUT, MODEL_INPUT, 3), include_top=False, weights="imagenet",
        include_preprocessing=True,  # primește valori 0..255
    )
    base.trainable = False
    x = base(x, training=False)
    x = tf.keras.layers.GlobalAveragePooling2D()(x)
    x = tf.keras.layers.Dropout(0.2)(x)
    outputs = tf.keras.layers.Dense(1, activation="sigmoid", name="lens_probability")(x)
    return tf.keras.Model(inputs, outputs), base


def augmenter(tf):
    return tf.keras.Sequential([
        tf.keras.layers.RandomFlip("horizontal_and_vertical"),
        tf.keras.layers.RandomRotation(0.1),
        tf.keras.layers.RandomContrast(0.2),
    ])


# ---------------------------------------------------------------- evaluare

def metrics(y_true: np.ndarray, prob: np.ndarray, threshold: float = 0.5) -> dict:
    pred = prob >= threshold
    truth = y_true >= 0.5
    tp = int(np.sum(pred & truth))
    tn = int(np.sum(~pred & ~truth))
    fp = int(np.sum(pred & ~truth))
    fn = int(np.sum(~pred & truth))
    precision = tp / (tp + fp) if tp + fp else 0.0
    recall = tp / (tp + fn) if tp + fn else 0.0
    return {
        "threshold": threshold,
        "count": int(len(y_true)),
        "accuracy": (tp + tn) / max(1, len(y_true)),
        "precision": precision,
        "recall_detection_rate": recall,
        "f1": 2 * precision * recall / (precision + recall) if precision + recall else 0.0,
        "false_positive_rate": fp / (fp + tn) if fp + tn else 0.0,
        "confusion": {"tp": tp, "fp": fp, "tn": tn, "fn": fn},
    }


def to_tflite(tf, model, representative: np.ndarray, seed: int) -> bytes:
    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    converter.optimizations = [tf.lite.Optimize.DEFAULT]
    # Imaginile sunt încărcate întâi toate „lentilă”, apoi „altceva”: primele 200 ar fi aproape doar lentile,
    # iar cuantizarea s-ar calibra greșit pentru „altceva”. De aceea eșantionul este amestecat.
    picked = np.random.default_rng(seed).permutation(len(representative))[:200]

    def samples():
        for img in representative[picked]:
            yield [img[None].astype(np.float32)]

    converter.representative_dataset = samples
    # Intrarea și ieșirea rămân float32: aplicația trimite valorile 0..255 și primește probabilitatea direct.
    return converter.convert()


def tflite_predict(tf, model_bytes: bytes, images: np.ndarray) -> np.ndarray:
    interpreter = tf.lite.Interpreter(model_content=model_bytes)
    interpreter.allocate_tensors()
    inp, out = interpreter.get_input_details()[0], interpreter.get_output_details()[0]
    result = []
    for img in images:
        interpreter.set_tensor(inp["index"], img[None].astype(np.float32))
        interpreter.invoke()
        result.append(float(interpreter.get_tensor(out["index"])[0][0]))
    return np.array(result)


# ---------------------------------------------------------------- program

def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--data", type=Path, default=Path("data"), help="folderul cu lens/ și other/")
    parser.add_argument("--out", type=Path, default=Path("out"), help="unde se scriu modelul și rezultatele")
    parser.add_argument("--epochs", type=int, default=15, help="epoci cu baza MobileNet înghețată")
    parser.add_argument("--fine-tune-epochs", type=int, default=10, help="epoci cu ultimele straturi deblocate")
    parser.add_argument("--seed", type=int, default=7)
    parser.add_argument("--install", action="store_true", help="copiază modelul în app/src/main/assets")
    parser.add_argument("--synthetic", action="store_true", help="date inventate, doar pentru verificarea scriptului")
    args = parser.parse_args()

    import tensorflow as tf  # importat aici, ca --help să meargă și fără TensorFlow

    tf.keras.utils.set_random_seed(args.seed)
    if args.synthetic:
        if args.install:
            raise SystemExit("Un model antrenat pe date inventate nu se instalează în aplicație.")
        images, labels, sessions = synthetic_dataset(480, args.seed)
    else:
        images, labels, sessions = load_dataset(args.data)

    train, val, test = split_by_session(sessions, args.seed)
    print(f"Imagini: {len(labels)} (lentilă {int(labels.sum())}, altceva {int(len(labels) - labels.sum())}); "
          f"antrenare {train.sum()}, validare {val.sum()}, test {test.sum()} (sesiuni: {len(set(sessions.tolist()))})")

    # Clasele dezechilibrate primesc greutăți, ca modelul să nu învețe să spună mereu „altceva”.
    positives = labels[train].sum()
    negatives = train.sum() - positives
    class_weight = {0: train.sum() / (2 * max(1, negatives)), 1: train.sum() / (2 * max(1, positives))}

    aug = augmenter(tf)
    train_ds = (tf.data.Dataset.from_tensor_slices((images[train], labels[train]))
                .shuffle(len(labels), seed=args.seed).batch(32)
                .map(lambda x, y: (aug(x, training=True), y)).prefetch(tf.data.AUTOTUNE))
    val_ds = tf.data.Dataset.from_tensor_slices((images[val], labels[val])).batch(64)

    model, base = build_model(tf)
    early = tf.keras.callbacks.EarlyStopping(monitor="val_loss", patience=4, restore_best_weights=True)
    model.compile(optimizer=tf.keras.optimizers.Adam(1e-3), loss="binary_crossentropy", metrics=["accuracy"])
    model.fit(train_ds, validation_data=val_ds, epochs=args.epochs, class_weight=class_weight, callbacks=[early])

    # Adaptare fină: se deblochează ultimele straturi ale bazei, cu rată de învățare mică.
    base.trainable = True
    for layer in base.layers[:-20]:
        layer.trainable = False
    model.compile(optimizer=tf.keras.optimizers.Adam(1e-5), loss="binary_crossentropy", metrics=["accuracy"])
    model.fit(train_ds, validation_data=val_ds, epochs=args.fine_tune_epochs, class_weight=class_weight, callbacks=[early])

    args.out.mkdir(parents=True, exist_ok=True)
    keras_prob = model.predict(images[test], verbose=0).ravel()
    model_bytes = to_tflite(tf, model, images[train], args.seed)
    tflite_prob = tflite_predict(tf, model_bytes, images[test])

    report = {
        "synthetic_data": bool(args.synthetic),
        "images": int(len(labels)),
        "sessions": len(set(sessions.tolist())),
        "test_sessions": sorted(set(sessions[test].tolist())),
        "keras_test": metrics(labels[test], keras_prob),
        "tflite_int8_test": metrics(labels[test], tflite_prob),
        # La pragul de respingere din aplicație: recall = câte lentile reale trec de rețea.
        "keras_test_app_threshold": metrics(labels[test], keras_prob, MIN_LENS_PROBABILITY),
        "tflite_int8_test_app_threshold": metrics(labels[test], tflite_prob, MIN_LENS_PROBABILITY),
        "tflite_size_kb": round(len(model_bytes) / 1024, 1),
    }
    model_path = args.out / "lens_classifier.tflite"
    model_path.write_bytes(model_bytes)
    (args.out / "metrics.json").write_text(json.dumps(report, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps(report, indent=2, ensure_ascii=False))
    print(f"Model: {model_path}")

    if args.install:
        APP_ASSET.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(model_path, APP_ASSET)
        print(f"Instalat în aplicație: {APP_ASSET}")


if __name__ == "__main__":
    main()
