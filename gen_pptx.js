const pptxgen = require('pptxgenjs');
const fs = require('fs');
const path = require('path');
const SKILL = 'C:/Users/tijan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/local-agent-mode-sessions/skills-plugin/30539b51-1a8c-44c4-90e1-a6a45044a2e4/0b8482b7-d3be-4e58-b406-0d88f6747aa5/skills/pptx';
const { applyTheme } = require(SKILL + '/scripts/apply_theme.js');

const THEME = {
  name: 'AntiCreep', headFontFace: 'Cambria', bodyFontFace: 'Calibri',
  colors: { dk1: '1B1F2A', lt1: 'FFFFFF', dk2: '2B3245', lt2: 'F1F3F7',
    accent1: 'E63946', accent2: '2F5496', accent3: '2E9E6B', accent4: 'F2A541', accent5: '6C7A96', accent6: 'C6E0B4',
    hlink: '2F5496', folHlink: '6C7A96' },
};

const pres = new pptxgen();
pres.layout = 'LAYOUT_WIDE'; // 13.33 x 7.5
pres.theme = { headFontFace: THEME.headFontFace, bodyFontFace: THEME.bodyFontFace };
pres.title = 'Detectorul de Creeps';
pres.author = 'Popa Tijana, Păun David';
const C = pres.SchemeColor;

pres.defineSlideMaster({
  title: 'TITLU', background: { color: THEME.colors.dk1 }, objects: [],
});
pres.defineSlideMaster({
  title: 'CONTINUT', background: { color: THEME.colors.lt1 },
  objects: [],
  slideNumber: { x: 12.3, y: 7.0, w: 0.6, h: 0.3, color: '6C7A96', fontSize: 11, align: 'right' },
});
pres.defineSlideMaster({
  title: 'DARK', background: { color: THEME.colors.dk1 }, objects: [],
});

function pngSize(file) {
  const b = fs.readFileSync(file);
  return { w: b.readUInt32BE(16), h: b.readUInt32BE(20) };
}
function addFit(slide, file, x, y, w, h, name) {
  const s = pngSize(file);
  const r = Math.min(w / s.w, h / s.h);
  const iw = s.w * r, ih = s.h * r;
  slide.addImage({ path: file, x: x + (w - iw) / 2, y: y + (h - ih) / 2, w: iw, h: ih, objectName: name,
    altText: name });
}
function title(slide, t) {
  slide.addText(t, { x: 0.6, y: 0.4, w: 12.1, h: 0.9, fontFace: 'Cambria', fontSize: 36, bold: true,
    color: C.text1, margin: 0, valign: 'middle', isTextBox: true, objectName: 'Titlu' });
}
function card(slide, x, y, w, h, head, body, color) {
  slide.addShape(pres.ShapeType.roundRect, { x, y, w, h, rectRadius: 0.12, fill: { color: C.background2 },
    line: { color: C.background2 }, objectName: 'Card ' + head });
  slide.addShape(pres.ShapeType.ellipse, { x: x + 0.3, y: y + 0.3, w: 0.55, h: 0.55, fill: { color },
    line: { color }, objectName: 'Marcaj ' + head });
  slide.addText(head, { x: x + 1.0, y: y + 0.25, w: w - 1.2, h: 0.65, fontFace: 'Cambria', fontSize: 20,
    bold: true, color: C.text1, margin: 0, valign: 'middle', isTextBox: true });
  slide.addText(body, { x: x + 0.3, y: y + 1.05, w: w - 0.6, h: h - 1.25, fontSize: 15, color: C.text2,
    margin: 0, valign: 'top', isTextBox: true });
}
const D = (f) => path.join(__dirname, f);

// 1. Titlu
{
  const s = pres.addSlide({ masterName: 'TITLU' });
  s.addShape(pres.ShapeType.ellipse, { x: 9.3, y: 1.4, w: 3.6, h: 3.6, fill: { color: C.accent1 }, line: { color: C.accent1 }, objectName: 'Lentila exterior' });
  s.addShape(pres.ShapeType.ellipse, { x: 10.0, y: 2.1, w: 2.2, h: 2.2, fill: { color: C.text1 }, line: { color: C.text1 }, objectName: 'Lentila mijloc' });
  s.addShape(pres.ShapeType.ellipse, { x: 10.7, y: 2.8, w: 0.8, h: 0.8, fill: { color: C.background1 }, line: { color: C.background1 }, objectName: 'Reflexie' });
  s.addText('Detectorul de Creeps', { x: 0.8, y: 2.0, w: 8.3, h: 1.3, fontFace: 'Cambria', fontSize: 54, bold: true, color: C.background1, margin: 0, isTextBox: true });
  s.addText('Aplicație Android care verifică o cameră de cazare pentru indicii de camere ascunse', { x: 0.8, y: 3.4, w: 8.0, h: 1.0, fontSize: 22, color: 'CADCFC', margin: 0, isTextBox: true });
  s.addText('Popa Tijana  ·  Păun David', { x: 0.8, y: 5.6, w: 8, h: 0.5, fontSize: 18, color: C.background1, margin: 0, isTextBox: true });
  s.addNotes('Prezentarea proiectului AntiCreep / Detectorul de Creeps.');
}

// 2. Problema
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Problema și motivația');
  card(s, 0.6, 1.7, 5.9, 4.6, 'Problema',
    'Camerele ascunse din cazări sunt ieftine și se pot ascunde în obiecte obișnuite. În studiul LAPD, cu ochiul liber s-a găsit doar 46,0% din ele.\n\nMetodele bune cer aparate speciale sau acoperă doar o parte din cazuri.', C.accent1);
  card(s, 6.8, 1.7, 5.9, 4.6, 'Soluția',
    'Folosim senzorii telefonului: magnetometrul, camera și blițul, plus o verificare a rețelei locale.\n\nAplicația oferă un nivel de risc (scăzut / mediu / ridicat) și încadrează zonele suspecte pe imagine.', C.accent3);
  s.addText('Atenție: aplicația indică indicii, nu dă o garanție că nu există camere.', { x: 0.6, y: 6.55, w: 11.5, h: 0.4, fontSize: 14, italic: true, color: 'C75B00', margin: 0, isTextBox: true });
}

// 2b. Stadiul actual
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Stadiul actual: ce există și ce lipsește');
  const hd = (x) => ({ text: x, options: { bold: true, color: C.background1, fill: { color: C.accent2 }, fontSize: 14 } });
  const cell = (x, o) => ({ text: x, options: Object.assign({ fontSize: 13, color: C.text1 }, o || {}) });
  const rows = [
    [hd('Metodă'), hd('Ce găsește'), hd('Limită')],
    [cell('Scanare de rețea (Fing, nmap)', { bold: true }), cell('Camere IP din aceeași rețea'), cell('Hoteluri cu clienți izolați, camere offline')],
    [cell('Detector RF', { bold: true }), cell('Camere care emit radio'), cell('Aparat separat, alarme false')],
    [cell('Lens finder și lanternă', { bold: true }), cell('Reflexia lentilei, fără rețea'), cell('Cameră întunecată, lentile mici ratate')],
    [cell('Infraroșu, cu camera frontală', { bold: true }), cell('LED-urile camerelor de noapte'), cell('Doar camere cu LED-uri IR')],
    [cell('Cercetare LAPD (senzor ToF)', { bold: true }), cell('Retroreflexie: 88,9% detecție la autori, față de 46,0% cu ochiul'), cell('Doar telefoane cu ToF, unghi de ±10°')],
  ];
  s.addTable(rows, { x: 0.6, y: 1.6, w: 12.1, colW: [3.6, 4.5, 4.0], rowH: 0.62, border: { type: 'solid', color: 'D0D5DD', pt: 1 }, fill: { color: C.background1 }, valign: 'middle', margin: [0.05, 0.1, 0.05, 0.1] });
  s.addText('AntiCreep combină pe un telefon obișnuit rețeaua, retroreflexia cu blițul, verificarea unghiului și confirmarea magnetică. Acuratețea nu este încă măsurată.', {
    x: 0.6, y: 5.5, w: 12.1, h: 0.7, fontSize: 16, bold: true, color: C.text1, margin: 0, valign: 'top', isTextBox: true });
  s.addText('Surse: pagina LAPD (KAIST, SenSys 2021), Help Net Security (23.11.2021), SANS ISC (11.04.2019), Fing (05.05.2026, pagină de producător).', {
    x: 0.6, y: 6.5, w: 11.5, h: 0.4, fontSize: 11, color: C.text2, margin: 0, isTextBox: true });
  s.addNotes('Cifrele LAPD sunt din rezumatul autorilor. Sursele complete sunt în secțiunea 1.2 a documentației.');
}

// 3. Metode
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Trei metode de verificare');
  const cols = [
    ['Magnetic', 'Magnetometrul măsoară câmpul în µT. După calibrare, un prag adaptiv semnalează dispozitive electronice ascunse.', C.accent2, 'Implementat'],
    ['Optic', 'Blițul clipește și se compară cadrele stins / aprins: lentila apare doar cu blițul. Rămân punctele mici și rotunde.', C.accent1, 'Implementat'],
    ['Rețea', 'Ping pe subrețea, porturi 554/8554/80/8080/8081 și servicii mDNS. Indiciul de rețea poate doar să crească nivelul.', C.accent4, 'Implementat'],
  ];
  cols.forEach(([h, b, col, st], i) => {
    const x = 0.6 + i * 4.1;
    card(s, x, 1.7, 3.9, 4.3, h, b, col);
    s.addText(st, { x: x + 0.3, y: 5.35, w: 3.3, h: 0.4, fontSize: 14, bold: true, color: st === 'Implementat' ? '1F7A52' : '9A6200', margin: 0, isTextBox: true });
  });
}

// 4. Fuziune
{
  const s = pres.addSlide({ masterName: 'DARK' });
  s.addText('Fuziunea scorurilor', { x: 0.6, y: 0.4, w: 12.1, h: 0.9, fontFace: 'Cambria', fontSize: 36, bold: true, color: C.background1, margin: 0, valign: 'middle', isTextBox: true });
  s.addText('n = numărul de module fizice (optic, magnetic) cu scor ≥ 0,5. Indiciul de rețea R poate doar ridica nivelul.', { x: 0.6, y: 1.4, w: 12.1, h: 0.8, fontSize: 18, color: 'CADCFC', margin: 0, isTextBox: true });
  const rows = [
    ['n = 0, fără R', 'SCĂZUT', '2E9E6B'],
    ['n = 1 sau doar R', 'MEDIU', 'F2A541'],
    ['n = 2 sau n = 1 + R', 'RIDICAT', 'E63946'],
  ];
  rows.forEach(([c, lvl, col], i) => {
    const x = 0.6 + i * 4.1;
    s.addShape(pres.ShapeType.roundRect, { x, y: 2.9, w: 3.9, h: 2.8, rectRadius: 0.12, fill: { color: C.text2 }, line: { color: C.text2 }, objectName: 'Card ' + lvl });
    s.addText(lvl, { x: x + 0.3, y: 3.2, w: 3.3, h: 1.0, fontFace: 'Cambria', fontSize: 40, bold: true, color: col, margin: 0, isTextBox: true });
    s.addText(c, { x: x + 0.3, y: 4.4, w: 3.3, h: 0.9, fontSize: 20, color: C.background1, margin: 0, valign: 'top', isTextBox: true });
  });
}

// 5. Flux de date
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Fluxul de date');
  addFit(s, D('fig_dfd_s.png'), 0.6, 1.5, 7.4, 5.4, 'Diagrama fluxului de date');
  s.addText([
    { text: 'Senzorii (magnetometru, cameră, bliț) alimentează procesele de analiză.', options: { bullet: true, breakLine: true } },
    { text: 'Modulul de fuziune combină scorurile într-un nivel de risc.', options: { bullet: true, breakLine: true } },
    { text: 'Rapoartele se salvează local, în baza de date SQLite.', options: { bullet: true } },
  ], { x: 8.4, y: 2.0, w: 4.3, h: 4.0, fontSize: 18, color: C.text2, paraSpaceAfter: 14, margin: 0, valign: 'top', isTextBox: true });
}

// 6. Use case
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Cazuri de utilizare');
  addFit(s, D('fig_usecase_s.png'), 0.6, 1.5, 6.2, 5.4, 'Diagrama cazurilor de utilizare');
  s.addText([
    { text: 'Pornește scanarea: magnetic, optic și, ulterior, rețea', options: { bullet: true, breakLine: true } },
    { text: 'Vezi nivelul de risc și zonele suspecte', options: { bullet: true, breakLine: true } },
    { text: 'Salvează, editează și șterge rapoarte', options: { bullet: true, breakLine: true } },
    { text: 'Consultă istoricul', options: { bullet: true } },
  ], { x: 7.3, y: 2.0, w: 5.4, h: 4.0, fontSize: 18, color: C.text2, paraSpaceAfter: 14, margin: 0, valign: 'top', isTextBox: true });
}

// 7. Ecrane
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Cele 12 ecrane ale aplicației');
  const sc = [
    ['1', 'Start', 'Pornire scanare, acces la istoric'],
    ['2', 'Pregătire', 'Avertisment, sfaturi, lumina din încăpere'],
    ['3', 'Triaj de rețea', 'Dispozitive suspecte din Wi-Fi'],
    ['4', 'Scanare optică', 'Bliț care clipește, unghi, zone bifate'],
    ['5', 'Scanare magnetică', 'Calibrare și citire în µT'],
    ['6', 'Rezultat', 'Risc, imagine cu chenar roșu'],
    ['7', 'Istoric rapoarte', 'Lista rapoartelor salvate'],
    ['8', 'Detalii raport', 'Vizualizare, editare, ștergere'],
    ['9', 'Setări', 'Prag, vibrație, ștergere istoric'],
    ['10', 'Ghid și Despre', 'Metode, limitări, ce faceți'],
    ['11', 'Rețele Wi-Fi', 'Nume de cameră, semnal'],
    ['12', 'Bluetooth', 'Dispozitive din jur, semnal'],
  ];
  sc.forEach(([n, h, b], i) => {
    const col = i % 5, row = Math.floor(i / 5);
    const x = 0.6 + col * 2.45, y = 1.5 + row * 1.9;
    s.addShape(pres.ShapeType.roundRect, { x, y, w: 2.25, h: 1.75, rectRadius: 0.12, fill: { color: C.background2 }, line: { color: C.background2 }, objectName: 'Ecran ' + h });
    s.addShape(pres.ShapeType.ellipse, { x: x + 0.2, y: y + 0.15, w: 0.5, h: 0.5, fill: { color: C.accent1 }, line: { color: C.accent1 }, objectName: 'Nr ' + n });
    s.addText(n, { x: x + 0.2, y: y + 0.15, w: 0.5, h: 0.5, fontSize: 16, bold: true, color: C.background1, align: 'center', valign: 'middle', margin: 0, isTextBox: true });
    s.addText(h, { x: x + 0.2, y: y + 0.72, w: 1.95, h: 0.35, fontFace: 'Cambria', fontSize: 14, bold: true, color: C.text1, margin: 0, isTextBox: true });
    s.addText(b, { x: x + 0.2, y: y + 1.07, w: 1.95, h: 0.6, fontSize: 12, color: C.text2, margin: 0, valign: 'top', isTextBox: true });
  });
}

// 8. CRUD
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Rapoarte salvate: CRUD cu SQLite');
  const ops = [
    ['Create', 'După scanare, utilizatorul dă un nume și o notă și salvează raportul, cu imaginea zonei suspecte.', C.accent3],
    ['Read', 'Istoricul listează rapoartele, iar ecranul de detalii arată scorurile și imaginea.', C.accent2],
    ['Update', 'Numele și nota se pot modifica, cu validare (nume ≤ 60, notă ≤ 500 de caractere).', C.accent4],
    ['Delete', 'Ștergerea cere confirmare printr-o fereastră de dialog.', C.accent1],
  ];
  ops.forEach(([h, b, col], i) => {
    const x = 0.6 + (i % 2) * 6.2, y = 1.7 + Math.floor(i / 2) * 2.55;
    card(s, x, y, 5.9, 2.35, h, b, col);
  });
}

// 9. Clase
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Arhitectura în clase');
  addFit(s, D('fig_clase_s.png'), 0.6, 1.5, 6.6, 5.4, 'Diagrama de clase');
  s.addText([
    { text: 'ModulDetecție: interfață comună pentru magnetic, optic și rețea', options: { bullet: true, breakLine: true } },
    { text: 'ModulFuziune: combină scorurile și stabilește nivelul', options: { bullet: true, breakLine: true } },
    { text: 'RaportScanare și RepozitoriuRapoarte: persistență locală', options: { bullet: true } },
  ], { x: 7.7, y: 2.0, w: 5.0, h: 4.0, fontSize: 18, color: C.text2, paraSpaceAfter: 14, margin: 0, valign: 'top', isTextBox: true });
}

// 10. Stadiu
{
  const s = pres.addSlide({ masterName: 'CONTINUT' });
  title(s, 'Stadiul proiectului');
  const stats = [['164', 'teste automate trec'], ['12', 'ecrane'], ['7', 'senzori și actuatoare']];
  stats.forEach(([n, l], i) => {
    const x = 0.6 + i * 4.1;
    s.addShape(pres.ShapeType.roundRect, { x, y: 1.6, w: 3.9, h: 1.9, rectRadius: 0.12, fill: { color: C.background2 }, line: { color: C.background2 }, objectName: 'Cifra ' + l });
    s.addText(n, { x: x + 0.3, y: 1.7, w: 3.3, h: 1.0, fontFace: 'Cambria', fontSize: 54, bold: true, color: C.accent1, margin: 0, isTextBox: true });
    s.addText(l, { x: x + 0.3, y: 2.75, w: 3.3, h: 0.6, fontSize: 16, color: C.text2, margin: 0, isTextBox: true });
  });
  s.addText('Pași următori', { x: 0.6, y: 3.9, w: 6, h: 0.5, fontFace: 'Cambria', fontSize: 22, bold: true, color: C.text1, margin: 0, isTextBox: true });
  s.addText([
    { text: 'Măsurarea acurateței pe telefon și ajustarea pragurilor', options: { bullet: true, breakLine: true } },
    { text: 'Rețeaua neuronală: strângerea datelor și antrenarea modelului (codul e gata)', options: { bullet: true, breakLine: true } },
    { text: 'Test complet pe telefon cu noile funcții', options: { bullet: true } },
  ], { x: 0.6, y: 4.5, w: 12, h: 2.2, fontSize: 18, color: C.text2, paraSpaceAfter: 10, margin: 0, valign: 'top', isTextBox: true });
}

// 11. Final
{
  const s = pres.addSlide({ masterName: 'TITLU' });
  s.addText('Vă mulțumim!', { x: 0.8, y: 2.6, w: 11.5, h: 1.3, fontFace: 'Cambria', fontSize: 54, bold: true, color: C.background1, margin: 0, isTextBox: true });
  s.addText('Întrebări?', { x: 0.8, y: 4.0, w: 11.5, h: 0.8, fontSize: 28, color: 'CADCFC', margin: 0, isTextBox: true });
}

(async () => {
  const out = path.join(__dirname, 'Detectorul-de-Creeps-Prezentare.pptx');
  await pres.writeFile({ fileName: out });
  await applyTheme(out, THEME);
  console.log('ok');
})();
