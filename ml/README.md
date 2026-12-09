# Rețeaua neuronală pentru lentile (F15)

Rețeaua verifică punctele găsite de detectorul clasic: primește un decupaj de 64 × 64 din jurul punctului și spune cât de probabil este o lentilă. Un punct pe care îl crede aproape sigur „altceva” (sub 15%) este respins; la celelalte, scorul devine media dintre scorul clasic și probabilitatea dată de rețea. Fără model, aplicația merge ca înainte, doar cu detectorul clasic.

Model: MobileNetV3-small preantrenat pe ImageNet, adaptat prin transfer learning în TensorFlow/Keras, exportat în TensorFlow Lite cu cuantizare INT8. În aplicație rulează cu LiteRT (fostul TensorFlow Lite).

## 1. Strângerea datelor, cu aplicația

1. În aplicație: **Setări → Rețea neuronală → Colectare date de antrenare** (pornit).
2. Pe **Scanarea optică** apar două butoane: **Salvează: lentilă** și **Salvează: altceva**. Fiecare apăsare salvează decupajele tuturor candidaților din imagine în acel moment.
   - Îndreptați telefonul spre o cameră reală (lentila vizibilă, blițul care clipește) și apăsați **lentilă** de mai multe ori, din unghiuri și distanțe diferite.
   - Îndreptați-l spre lucruri care dau alarme false (becuri, șuruburi, crom, rame, oglinzi, ecrane) și apăsați **altceva**.
   - Atenție: un buton salvează **toți** candidații din imagine. Apăsați **lentilă** doar când în chenar e doar lentila.
3. Fiecare deschidere a scanării optice este o **sesiune**. Faceți cel puțin 10 sesiuni, în locuri diferite și cu camere diferite; testul se face pe sesiuni pe care modelul nu le-a văzut.
4. Țintă orientativă: câteva sute de decupaje pe fiecare clasă.

Fișierele ajung pe telefon în `Android/data/com.example.detectorulcreeps/files/dataset/lens` și `.../other`. Le copiați pe calculator cu Android Studio (Device Explorer) sau cu:

```bash
adb pull /sdcard/Android/data/com.example.detectorulcreeps/files/dataset ml/data
```

## 2. Antrenarea

Cerințe: Python 3.10–3.12 și pachetele din `requirements.txt`. Merge și pe procesor, fără placă video; pe câteva sute de imagini durează câteva minute. Se poate rula și în Google Colab.

```bash
pip install -r ml/requirements.txt
```
```bash
python ml/train_lens_classifier.py --data ml/data --out ml/out
```

Scriptul scrie `ml/out/lens_classifier.tflite` și `ml/out/metrics.json`, cu rezultatele pe setul de test: rata de detecție, precizia, F1, rata de alarme false, atât pentru modelul Keras, cât și pentru cel cuantizat INT8.

Doar pentru verificarea scriptului, fără date reale:

```bash
python ml/train_lens_classifier.py --synthetic --out ml/out_test
```

Un model antrenat pe date inventate nu se pune în aplicație (scriptul refuză `--install` cu `--synthetic`).

### Antrenarea în Google Colab (fără instalare pe calculator)

1. Arhivați folderul cu date: `data/lens/...` și `data/other/...` într-un fișier `data.zip`.
2. Deschideți [colab.research.google.com](https://colab.research.google.com), creați un notebook nou și încărcați (iconița de folder din stânga) `data.zip` și `train_lens_classifier.py`.
3. Rulați, fiecare într-o celulă:

```
!unzip -q data.zip
```
```
!python train_lens_classifier.py --data data --out out
```

TensorFlow e deja instalat în Colab. Opțional, pentru viteză: Runtime → Change runtime type → GPU.

4. Descărcați `out/lens_classifier.tflite` și `out/metrics.json` (clic dreapta pe fișier → Download).
5. Puneți `lens_classifier.tflite` în `app/src/main/assets/` din proiect și reconstruiți aplicația.

## 3. Punerea modelului în aplicație

```bash
python ml/train_lens_classifier.py --data ml/data --out ml/out --install
```

Copiază modelul în `app/src/main/assets/lens_classifier.tflite`. După un nou build, **Setări → Rețea neuronală** arată „Model încărcat”, iar pe scanarea optică apare „Rețea neuronală activă”.

## Ce trebuie spus cinstit

- Rezultatele depind în întregime de date. Cu puține sesiuni, cifrele de pe test sunt nesigure.
- Comparați rezultatul cu detectorul clasic pe aceleași sesiuni de test, înainte să spuneți că rețeaua ajută.
- Decupajele `other` trebuie să conțină exact lucrurile care dau alarme false; altfel rețeaua nu învață să le deosebească.
