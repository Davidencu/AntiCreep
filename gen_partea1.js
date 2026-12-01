// Documentația AntiCreep, Partea I: introducere, motivație și stadiul actual.
// Structura și aspectul urmează documentul de referință „Manusa_Documentatie_Partea1.docx".
// Faptele despre alte soluții și despre context vin din sursele din bibliografie, citite la 25.11.2026.
const fs = require('fs');
const {
  Document, Packer, Paragraph, TextRun, HeadingLevel, Table, TableRow, TableCell, WidthType, ShadingType,
  AlignmentType, LevelFormat, BorderStyle, Footer, PageNumber, ExternalHyperlink,
} = require('docx');

const TEAL = '1F5C73';
const GREY = '5B6670';
const W = 9026; // A4, margini de 2,54 cm

const t = (text, o = {}) => new TextRun({ text, ...o });
const p = (text, o = {}) => new Paragraph({ spacing: { after: 120, line: 276 }, ...o, children: [t(text)] });
// Paragraf cu o etichetă îngroșată la început, ca în documentul de referință.
const lead = (label, text) => new Paragraph({ spacing: { after: 120, line: 276 }, children: [t(label + ' ', { bold: true }), t(text)] });
const h1 = (text) => new Paragraph({ heading: HeadingLevel.HEADING_1, children: [t(text)] });
const h2 = (text) => new Paragraph({ heading: HeadingLevel.HEADING_2, children: [t(text)] });
const li = (text) => new Paragraph({ numbering: { reference: 'bul', level: 0 }, spacing: { after: 60, line: 276 }, children: [t(text)] });

const line = { style: BorderStyle.SINGLE, size: 4, color: 'BFC8CE' };
const borders = { top: line, bottom: line, left: line, right: line };
function table(cols, head, rows, highlightLast = false) {
  const cell = (text, w, hd, hl) => new TableCell({
    borders, width: { size: w, type: WidthType.DXA },
    margins: { top: 60, bottom: 60, left: 100, right: 100 },
    shading: hd ? { type: ShadingType.CLEAR, fill: 'DCE8EE', color: 'auto' } : hl ? { type: ShadingType.CLEAR, fill: 'F1F6F8', color: 'auto' } : undefined,
    children: [new Paragraph({ children: [t(text, { bold: hd || hl, size: 19 })] })],
  });
  return new Table({
    width: { size: W, type: WidthType.DXA }, columnWidths: cols,
    rows: [
      new TableRow({ tableHeader: true, children: head.map((x, i) => cell(x, cols[i], true, false)) }),
      ...rows.map((r, ri) => new TableRow({ cantSplit: true, children: r.map((x, i) => cell(x, cols[i], false, highlightLast && ri === rows.length - 1)) })),
    ],
  });
}

const children = [];

// ---------------------------------------------------------------- pagina de titlu
children.push(new Paragraph({ spacing: { after: 240 }, children: [t('[Universitatea] · [Facultatea] · SMA/CHS', { color: GREY, size: 20 })] }));
children.push(new Paragraph({ spacing: { after: 60 }, children: [t('AntiCreep', { bold: true, size: 56, color: TEAL })] }));
children.push(new Paragraph({ spacing: { after: 120 }, children: [t('Detectorul de Creeps: verificarea preliminară a unei camere de cazare, cu telefonul', { size: 30, color: GREY })] }));
children.push(new Paragraph({ spacing: { after: 240 }, children: [t('Documentația proiectului — Partea I: introducere, motivație și stadiul actual', { bold: true, size: 26 })] }));
children.push(p('Echipa: Popa Tijana, Păun David'));
children.push(p('Coordonator: [numele coordonatorului]'));
children.push(new Paragraph({ spacing: { after: 360 }, children: [t('Noiembrie 2026', { color: GREY })] }));

// ---------------------------------------------------------------- 1. Introducere
children.push(h1('1. Introducere'));
children.push(h2('1.1. Contextul'));
children.push(p(
  'Camerele miniaturale pot fi ascunse în obiecte obișnuite: detectoare de fum, ceasuri digitale, încărcătoare USB, purificatoare de aer ' +
  'sau decorațiuni de perete [6], [7]. Într-un spațiu de cazare închiriat (cameră de hotel, apartament), oaspetele nu controlează ce se află în încăpere.'));
children.push(p(
  'Problema este recunoscută de platforme și de lege. Airbnb a interzis, din 30 aprilie 2024, camerele de securitate din interiorul locuințelor din anunțuri, ' +
  'indiferent de locul lor, de scop sau de faptul că au fost anunțate în prealabil [1]. În România, a fotografia, a filma sau a asculta o persoană într-o locuință ' +
  'sau într-o încăpere fără drept este infracțiunea de violare a vieții private, iar montarea de aparate de înregistrare în acest scop are pedeapsă mai mare [2].'));
children.push(p(
  'Legea și regulile platformelor nu ajută însă un oaspete care vrea să afle, în seara sosirii, dacă încăperea are o cameră. ' +
  'Pentru asta există câteva metode (inspecția vizuală, scanarea rețelei, detectoare dedicate), fiecare cu limite clare, descrise în capitolul 3.'));

children.push(h2('1.2. Proiectul pe scurt'));
children.push(p(
  'AntiCreep (Detectorul de Creeps) este o aplicație Android care ajută pe cineva aflat într-un spațiu de cazare să verifice rapid dacă există indicii ale unei camere ascunse, ' +
  'folosind doar telefonul. Este o verificare preliminară, nu o garanție: un rezultat „risc scăzut” nu înseamnă că nu există o cameră.'));
children.push(lead('Cele trei verificări.', 'Scanarea merge de la larg la îngust, ca utilizatorul să nu fie nevoit să verifice fiecare colț al încăperii:'));
children.push(li('Triaj de rețea. Aplicația caută în rețeaua Wi-Fi locală dispozitive care se comportă ca o cameră: ping pe adresele subrețelei, conectare pe porturile 554, 8554, 80, 8080 și 8081, căutare de servicii mDNS (_rtsp._tcp și _http._tcp) și descoperire multicast SSDP (UPnP) și WS-Discovery (ONVIF), la care camerele răspund direct. Routerul nu este considerat suspect. Un port web singur (80, 8080, 8081) nu face un dispozitiv suspect, pentru că și imprimantele și televizoarele îl au: aplicația citește răspunsul serverului și caută semne de cameră (cuvinte ca „IP Camera” sau „Hikvision”, un flux video).'));
children.push(li('Scanare optică. Blițul clipește (500 ms aprins, 500 ms stins), iar aplicația compară cadrul cu blițul aprins cu cel stins. Lentila unei camere reflectă lumina înapoi spre telefon (retroreflexie) și apare doar cu blițul, în timp ce becurile și ferestrele dispar din diferență. Se păstrează punctele mici, rotunde și foarte luminoase, încadrate cu roșu. Pentru mai puține alarme false, un punct se păstrează doar dacă: nu era deja luminos în cadrul cu blițul stins (altfel este un bec sau un LED, nu o lentilă), iese în evidență față de împrejurimi (sticla unei lentile este întunecată, o sclipire pe metal sau pe un corp alb lucios nu) și rămâne în același loc de la un cadru la altul. Punctele apropiate se unesc într-un singur chenar, cel mult trei pe imagine, iar o scenă cu multe puncte luminoase primește un scor mai mic.'));
children.push(li('Confirmare magnetică. După o calibrare de 3 secunde pe fundalul încăperii, magnetometrul semnalează un câmp anormal lângă un obiect, ca indiciu al unui aparat electronic activ.'));
children.push(lead('Rezultatul.',
  'Fiecare modul fizic (optic, magnetic) „semnalează” când scorul lui, din intervalul [0, 1], ajunge la prag (0,50 implicit, reglabil între 0,30 și 0,80). ' +
  'Fie n numărul modulelor care semnalează. Cu n = 0 riscul este scăzut, cu n = 1 mediu, cu n = 2 ridicat. Indiciul de rețea poate doar să ridice nivelul: doar el înseamnă risc mediu, iar n = 1 împreună cu el înseamnă risc ridicat. ' +
  'Un triaj de rețea incomplet nu coboară niciodată nivelul.'));
children.push(lead('Pentru utilizator.',
  'Aplicația are 11 ecrane. Pe lângă cele trei verificări, utilizatorul are un ecran de pregătire (cu nivelul luminii din încăpere, măsurat cu senzorul de lumină), ' +
  'o verificare a unghiului (o lentilă slăbește sau dispare când telefonul se înclină cu 15–25°, un LED rămâne), o listă de 8 zone obișnuite de verificat, cu bife, avertizare când telefonul se mișcă prea repede (giroscop), ' +
  'vibrație la risc ridicat, rapoarte salvate local în SQLite (creare, citire, editare, ștergere), setări, un ghid și un ecran separat cu rețelele Wi-Fi din jur și puterea semnalului lor (unele camere își fac propriul Wi-Fi, cu un nume ca „IPC-…”). Totul rulează pe telefon, fără server.'));
children.push(p('Aplicația este scrisă în Kotlin, cu interfață Jetpack Compose, și folosește CameraX pentru cameră și bliț.'));

children.push(h2('1.3. Obiective'));
children.push(li('O primă verificare rapidă a unei camere de cazare, făcută cu un telefon obișnuit, fără aparate suplimentare.'));
children.push(li('Combinarea mai multor metode într-un singur nivel de risc, ca limitele uneia să fie acoperite parțial de celelalte.'));
children.push(li('Un rezultat explicat: utilizatorul vede ce modul a semnalat, unde (zone încadrate pe imagine) și ce are de verificat în continuare.'));
children.push(li('Rapoarte salvate pe telefon, pe care utilizatorul le poate consulta, edita și șterge.'));
children.push(li('Protecția datelor: imaginile și rapoartele rămân pe telefon, iar triajul sondează doar rețeaua la care este conectat utilizatorul.'));
children.push(p(
  'AntiCreep nu garantează că un spațiu este liber de dispozitive de supraveghere și nu are rol juridic. Dacă găsiți un dispozitiv suspect, nu îl atingeți: ' +
  'fotografiați-l și anunțați gazda, platforma sau autoritățile.'));

children.push(h2('1.4. Structura documentului'));
children.push(p(
  'Capitolul 2 prezintă motivația proiectului: de ce problema contează și ce lipsește din felul în care este abordată astăzi. ' +
  'Capitolul 3 descrie stadiul actual: metodele de verificare și soluțiile din cercetare, apoi poziționează proiectul față de ele. ' +
  'Sursele sunt numerotate în bibliografie și citate în text între paranteze drepte.'));

// ---------------------------------------------------------------- 2. Motivație
children.push(h1('2. Motivație'));
children.push(h2('2.1. Amploarea problemei'));
children.push(p(
  'Lucrările de cercetare descriu apariția camerelor ascunse în hoteluri și în locuințe închiriate ca pe o problemă de confidențialitate serioasă. ' +
  'Autorii SCamF, de exemplu, vorbesc despre incidente tot mai dese în care imagini ale unor persoane din spații sensibile, cum sunt camerele de hotel sau locuințele închiriate prin Airbnb, ' +
  'sunt transmise prin camere wireless ușor de instalat [3]. Autorul unui articol SANS descrie drept situație tipică un proprietar fără cunoștințe avansate, care folosește camere ieftine, conectate la rețeaua locală [6].'));
children.push(p(
  'Faptul că o platformă mare a interzis camerele din interiorul locuințelor din anunțuri [1] și că legea română pedepsește filmarea într-o locuință fără drept [2] arată că problema nu este una imaginară. ' +
  'Documentul nu folosește cifre despre cât de des apar camerele ascunse în cazări, pentru că nu am avut la îndemână o sursă verificabilă pentru ele.'));
children.push(h2('2.2. Ce scapă metodelor existente'));
children.push(p(
  'Omul singur le găsește greu. În studiul autorilor LAPD, cu 379 de participanți, căutarea cu ochiul liber a găsit doar 46,0% din camerele ascunse [4]. ' +
  'Cifra este cea din rezumatul autorilor; pagina proiectului nu spune cum este definită rata de detecție.'));
children.push(p(
  'Metodele care ajută au și ele limite. Autorii SCamF scriu că majoritatea detectoarelor comerciale (cele RF și cele de lentile) nu sunt ușor de folosit, au acuratețe slabă și cer un aparat separat [3]. ' +
  'Scanarea rețelei vede doar camerele din aceeași rețea; hotelurile izolează adesea clienții, iar o cameră care înregistrează local sau stă într-o rețea separată nu apare [6], [7]. ' +
  'Metodele de analiză a traficului Wi-Fi acoperă doar camerele care transmit video în direct [3]. Autorii SCamF recomandă singuri să fie completate cu metode bazate pe semnale RF sau pe proprietățile optice ale lentilei [3].'));
children.push(h2('2.3. De ce un telefon obișnuit'));
children.push(p(
  'Telefonul este la îndemâna oricui și are deja camera, blițul, magnetometrul, giroscopul și radioul Wi-Fi. O scanare de rețea cu o aplicație nu cere hardware suplimentar [7]. ' +
  'Metoda LAPD, în schimb, cere un senzor time-of-flight, care nu este încă răspândit pe telefoane, și durează aproximativ un minut pe obiect [5]. ' +
  'Un instrument care folosește doar componente uzuale poate fi folosit de mai mulți oameni și pe mai multe telefoane. Totul rulează local, deci imaginile și rapoartele nu pleacă de pe telefon.'));
children.push(h2('2.4. Rezultatul trebuie explicat'));
children.push(p(
  'Un detector care spune doar „cameră găsită” sau „nimic” nu ajută un utilizator care nu știe ce să verifice mai departe, iar o alarmă falsă poate speria degeaba. ' +
  'De aceea AntiCreep arată ce modul a semnalat și de ce, încadrează punctele suspecte pe imagine și dă o listă de zone obișnuite de verificat, cu bife, ca să nu rămână colțuri uitate.'));
children.push(h2('2.5. Motivația echipei'));
children.push(p(
  'Proiectul reunește mai multe domenii: aplicații Android cu senzori, procesare de imagine, rețele, baze de date locale și testare automată. ' +
  'Fiecare componentă poate fi verificată cu măsurători concrete: scorul optic al unui punct de test, detectarea unui dispozitiv cunoscut în rețea, abaterea magnetică față de fundal. ' +
  'Aplicația are 153 de teste automate care trec pe calculator. Acuratețea detecției pe scenarii reale nu a fost însă măsurată încă.'));

// ---------------------------------------------------------------- 3. Stadiul actual
children.push(h1('3. Stadiul actual'));
children.push(p(
  'Înainte să construim aplicația, am citit ce s-a făcut deja pentru găsirea camerelor ascunse: metode folosite de oameni, aplicații și lucrări de cercetare. '
  + 'AntiCreep nu pornește de la zero: preia ideile care funcționează pe un telefon obișnuit și continuă cu ce lipsește din ele. '
  + 'Subcapitolele 3.1–3.6 descriu ce s-a făcut înaintea noastră, 3.7 le compară, iar 3.8 spune de unde pornim și ce continuăm.'));
children.push(h2('3.1. Inspecția vizuală și lanterna'));
children.push(p(
  'Cea mai simplă metodă este căutarea obiectelor care par puse la un loc nepotrivit: un detector de fum într-o baie sau mai mulți într-o cameră, un încărcător USB care ascunde un loc pentru card de memorie, un ceas digital [7]. ' +
  'Într-o cameră întunecată, o lanternă mișcată la unghiuri diferite poate scoate în evidență sclipirea unei lentile [7]. Metoda nu cere nimic, dar depinde de atenția omului: în studiul LAPD, cu ochiul liber s-a găsit 46,0% din camere [4].'));
children.push(h2('3.2. Scanarea rețelei'));
children.push(p(
  'Aplicații ca Fing listează dispozitivele din rețeaua Wi-Fi la care ești conectat, cu producătorul și modelul, iar un al doilea Wi-Fi apărut în locație poate indica o cameră IP separată [7]. ' +
  'Pentru utilizatori tehnici, autorul articolului SANS propune o scanare cu nmap, pe porturile folosite de serverele web ale camerelor (80, 8000, 8080, 443 și altele), deoarece majoritatea camerelor ieftine rulează un server web [6]. ' +
  'Limitele sunt aceleași în ambele surse: scanarea vede doar camerele din rețeaua scanată. Un dispozitiv aflat în alt VLAN sau protejat de firewall nu apare [6], iar hotelurile folosesc adesea izolarea clienților [7]. ' +
  'Pagina Fing aparține producătorului aplicației, deci este o sursă mai puțin neutră.'));
children.push(h2('3.3. Analiza traficului Wi-Fi'));
children.push(p(
  'Cercetarea a mers mai departe de simpla listă de dispozitive. Wu și Lagesse înregistrează un clip video cu telefonul și, în același timp, traficul wireless din apropiere, apoi compară câți octeți pe secundă trimite fiecare dispozitiv cu mișcarea din clip: ' +
  'o cameră care transmite scena pe care o filmezi trimite mai mult când te miști [8]. Cu o regulă cu prag, autorii raportează o acuratețe de peste 87% și un scor F1 de 0,88, iar cu o rețea neuronală acuratețea ajunge la 97% [8]. ' +
  'Datele principale vin însă de la un singur model de cameră Wi-Fi și un singur telefon [8].'));
children.push(p(
  'SCamF (ACSAC 2022) analizează traficul Wi-Fi criptat de pe un telefon Android și reconstruiește mărimile cadrelor video din el. Evaluat pe 20 de tipuri de camere wireless, el clasifică camerele cu o acuratețe de 0,98 și detectează camerele care înregistrează cu o rată de detecție de 0,97, ' +
  'cu rate de alarme false de 0 pentru dispozitivele care nu sunt camere și de 0,031 pentru camerele care nu înregistrează [3]. Metoda poate localiza camera cu erori de ordinul centimetrilor, dar vede doar camerele care transmit în direct prin Wi-Fi, nu pe cele care stochează local sau transmit mai târziu [3].'));
children.push(h2('3.4. Detectoare RF și optice dedicate'));
children.push(p(
  'Detectoarele RF captează semnalele radio ale camerelor și pot găsi camere din altă rețea, dar sunt aparate separate care dau alarme false de la routere, boxe Bluetooth și alte aparate [7]. Autorul SANS spune deschis că nu știe cât de bine funcționează și se așteaptă atât la camere ratate, cât și la alarme false [6]. ' +
  'Detectoarele optice dedicate (lens finder) folosesc LED-uri roșii care se reflectă în lentile și merg și fără rețea, dar cer o cameră întunecată și răbdare, iar lentilele foarte mici pot fi ratate [7]. ' +
  'Autorii SCamF consideră că aceste detectoare comerciale au acuratețe slabă [3].'));
children.push(h2('3.5. Infraroșu, cu camera frontală'));
children.push(p(
  'Camerele cu vedere nocturnă emit lumină infraroșie, pe care ochiul nu o vede. Camera frontală a multor telefoane nu are filtru IR, deci într-o încăpere complet întunecată LED-urile apar ca puncte mici albe sau violet [7]. ' +
  'Metoda este gratuită, dar găsește doar camerele cu LED-uri infraroșii.'));
children.push(h2('3.6. Cercetare: LAPD, cu senzorul time-of-flight'));
children.push(p(
  'LAPD (Laser-Assisted Photography Detection, ACM SenSys 2021) folosește senzorul time-of-flight al unor telefoane: emite impulsuri laser, iar lentila ascunsă le reflectă mai puternic decât obiectele din jur, prin retroreflexie. ' +
  'Aplicația procesează zonele cu reflectivitate neobișnuit de mare și le arată pe ecran [4], [5]. În studiul autorilor, cu 379 de participanți, detecția a fost de 88,9%, față de 46,0% cu ochiul liber [4]. ' +
  'Limitele spuse de autori: reflexia se vede doar într-o zonă îngustă (±10° față de axa camerei), distanța trebuie să fie potrivită, iar rezoluția mică a senzorului dă alarme false, filtrate prin prelucrare de imagine și învățare automată [4]. ' +
  'Un articol despre lucrare adaugă că scanarea durează aproximativ un minut pe obiect, că senzorii time-of-flight nu sunt încă larg răspândiți și că autorii văd lanterna și camera obișnuită ca îmbunătățiri posibile [5].'));

children.push(h2('3.7. Comparație'));
children.push(p('Tabelul 1 rezumă soluțiile descrise și le compară cu proiectul nostru.'));
children.push(table([1900, 2000, 2150, 2976], ['Soluție', 'Ce detectează', 'Ce cere', 'Limitare principală'], [
  ['Inspecție vizuală și lanternă [4], [7]', 'obiecte suspecte, sclipirea lentilei', 'nimic, doar atenție', 'cu ochiul liber s-a găsit 46,0% din camere'],
  ['Scanare de rețea: Fing, nmap [6], [7]', 'camere IP din aceeași rețea', 'telefon sau laptop, acces la Wi-Fi', 'nu vede alt VLAN, camere offline, rețele cu clienți izolați'],
  ['Analiza traficului Wi-Fi: Wu și Lagesse, SCamF [3], [8]', 'camere care transmit video în direct', 'telefon plus monitorizare Wi-Fi', 'doar camere care transmit în direct; evaluări pe puține modele'],
  ['Detector RF [3], [7]', 'camere care emit radio', 'aparat separat', 'alarme false de la routere și Bluetooth; acuratețe slabă'],
  ['Detector optic dedicat [3], [7]', 'lentile, prin reflexia unor LED-uri', 'aparat separat, cameră întunecată', 'lentilele mici pot fi ratate'],
  ['Infraroșu cu camera frontală [7]', 'LED-urile IR ale camerelor de noapte', 'telefon, cameră complet întunecată', 'doar camerele cu LED-uri IR'],
  ['LAPD [4], [5]', 'reflexia lentilei, fără rețea', 'telefon cu senzor time-of-flight', 'unghi de ±10°, aproximativ un minut pe obiect'],
  ['AntiCreep (acest proiect)', 'dispozitive de cameră în rețea, reflexia lentilei, câmp magnetic', 'telefon obișnuit, cu bliț și magnetometru', 'acuratețe nemăsurată încă; nu vede camere offline'],
], true));
children.push(new Paragraph({ spacing: { before: 60, after: 160 }, children: [t('Tabelul 1. Soluții existente pentru găsirea camerelor ascunse', { italics: true, size: 19, color: GREY })] }));

children.push(h2('3.8. De unde pornim și ce continuăm'));
children.push(p(
  'AntiCreep nu propune o metodă nouă. Preia, din ce s-a făcut înaintea noastră, ideile care se pot aplica pe un telefon obișnuit, fără aparate suplimentare, și le continuă într-un singur sistem. ' +
  'Sursele spun chiar ele că nicio metodă nu acoperă toate cazurile și recomandă combinarea lor [3], [7].'));
children.push(table([2500, 3000, 3526], ['Ce s-a făcut înaintea noastră', 'Ce preluăm', 'Ce continuăm sau adăugăm'], [
  ['Scanarea rețelei: Fing, nmap [6], [7]', 'Căutarea de porturi de cameră pe adresele subrețelei', 'Adăugăm servicii mDNS și un singur rezultat împreună cu celelalte metode. Indiciul de rețea poate doar ridica nivelul de risc, iar routerul nu e socotit suspect'],
  ['Analiza traficului Wi-Fi: Wu și Lagesse, SCamF [3], [8]', 'Ideea că o cameră care transmite video se trădează prin trafic', 'Nu am implementat-o: AntiCreep nu analizează traficul. Rămâne de continuat'],
  ['Retroreflexia lentilei: LAPD și detectoarele optice [4], [5], [7]', 'Principiul fizic: lentila reflectă lumina înapoi spre sursă', 'Îl facem cu blițul și camera obișnuită, fără senzor time-of-flight, cum sugerează autorii LAPD [5]. Adăugăm diferența dintre cadrele cu blițul stins și aprins, încadrarea punctelor pe imagine și verificarea unghiului'],
  ['Infraroșu cu camera frontală [7]', 'Ideea LED-urilor IR văzute ca puncte albe sau violet', 'Îl facem ca mod al scanării optice: puncte mici, rotunde, foarte luminoase într-o încăpere întunecată; violet scor întreg, alb 0,7'],
  ['Detectoare RF [3], [7]', 'Nimic: cer un aparat separat', 'Nu le folosim; indiciul de rețea acoperă doar camerele din Wi-Fi'],
  ['Magnetometrul: nu apare în sursele citite', 'Nimic din surse', 'Este alegerea noastră pentru confirmarea de aproape; eficiența lui trebuie măsurată de noi'],
]));
children.push(new Paragraph({ spacing: { before: 60, after: 160 }, children: [t('Tabelul 2. Ce preluăm din lucrările anterioare și ce continuăm', { italics: true, size: 19, color: GREY })] }));
children.push(p(
  'Proiectul are și limite asumate. Acuratețea detecției nu a fost măsurată, deci nu susținem că AntiCreep depășește LAPD sau alte metode. ' +
  'Verificarea unghiului și pragurile optice trebuie ajustate pe lentile reale, iar triajul de rețea trebuie verificat într-o rețea reală. ' +
  'Aplicația nu vede camere offline sau care stau într-o rețea separată. Evaluarea ei va urma protocolul din documentația principală, cu mai multe încercări pe fiecare scenariu, și nu a fost încă făcută.'));

// ---------------------------------------------------------------- Bibliografie
children.push(h1('Bibliografie'));
const refs = [
  ['[1]', 'Airbnb. An update on our policy on security cameras. 11 martie 2024. ', 'https://news.airbnb.com/an-update-on-our-policy-on-security-cameras', ' (accesat la 25.11.2026).'],
  ['[2]', 'Codul penal al României, art. 226 — Violarea vieții private. Text consolidat pe site-ul e-juridic.manager.ro (nu este textul oficial din Monitorul Oficial; adresa paginii cu art. 226 este cea de mai jos). ', 'https://e-juridic.manager.ro/codul-penal/titlu-11/capitol-35/sectiune-0/articol-230.html', ' (accesat la 25.11.2026).'],
  ['[3]', 'Heo J, Gil S, Jung Y, Kim J, Kim D, Park W, Kim Y, Shin KG, Lee C-H. Are There Wireless Hidden Cameras Spying on Me? Annual Computer Security Applications Conference (ACSAC), 2022. doi:10.1145/3564625.3564632.', '', ''],
  ['[4]', 'LAPD: Hidden Spy Camera Detection using Smartphone Time-of-Flight Sensors. ACM SenSys 2021. Pagina proiectului, KAIST CyPhy Lab: ', 'https://www.cyphy.kaist.ac.kr/research/lapd', '. Lucrarea: doi:10.1145/3485730.3485941 (accesat la 25.11.2026; am citit pagina proiectului, nu lucrarea).'],
  ['[5]', 'Zorz Z. How to find hidden spy cameras with a smartphone. Help Net Security, 23 noiembrie 2021. ', 'https://www.helpnetsecurity.com/2021/11/23/find-hidden-cameras-smartphone/', ' (accesat la 25.11.2026).'],
  ['[6]', 'Ullrich J. How to Find Hidden Cameras in your AirBNB. SANS Internet Storm Center, 11 aprilie 2019. ', 'https://isc.sans.edu/diary/24834', ' (accesat la 25.11.2026).'],
  ['[7]', 'Fing Team. How to Find Hidden Cameras in an Airbnb or Hotel. Fing, 5 mai 2026 (pagină a producătorului aplicației). ', 'https://www.fing.com/news/how-to-find-hidden-cameras-in-your-airbnb/', ' (accesat la 25.11.2026).'],
  ['[8]', 'Wu K, Lagesse B. Detecting Hidden Webcams with Delay-Tolerant Similarity of Simultaneous Observation. Pervasive and Mobile Computing (acceptat); arXiv:1901.02818. ', 'https://arxiv.org/abs/1901.02818', ' (accesat la 25.11.2026).'],
];
for (const [id, a, url, b] of refs) {
  const kids = [t(`${id} ${a}`, { size: 20 })];
  if (url) kids.push(new ExternalHyperlink({ link: url, children: [t(url, { size: 20, color: '1F4E9E', underline: {} })] }));
  if (b) kids.push(t(b, { size: 20 }));
  children.push(new Paragraph({ spacing: { after: 80 }, indent: { left: 360, hanging: 360 }, children: kids }));
}

// ---------------------------------------------------------------- document
const doc = new Document({
  creator: 'Popa Tijana, Păun David',
  title: 'AntiCreep: documentația proiectului, Partea I',
  styles: {
    default: { document: { run: { font: 'Calibri', size: 22 } } },
    paragraphStyles: [
      { id: 'Heading1', name: 'Heading 1', basedOn: 'Normal', next: 'Normal', quickFormat: true,
        run: { size: 32, bold: true, color: TEAL }, paragraph: { spacing: { before: 360, after: 140 }, outlineLevel: 0, keepNext: true } },
      { id: 'Heading2', name: 'Heading 2', basedOn: 'Normal', next: 'Normal', quickFormat: true,
        run: { size: 25, bold: true, color: TEAL }, paragraph: { spacing: { before: 240, after: 100 }, outlineLevel: 1, keepNext: true } },
    ],
  },
  numbering: { config: [{ reference: 'bul', levels: [{ level: 0, format: LevelFormat.BULLET, text: '•', alignment: AlignmentType.LEFT,
    style: { paragraph: { indent: { left: 540, hanging: 270 } } } }] }] },
  sections: [{
    properties: { page: { size: { width: 11906, height: 16838 }, margin: { top: 1440, right: 1440, bottom: 1440, left: 1440 } } },
    footers: { default: new Footer({ children: [new Paragraph({ alignment: AlignmentType.CENTER,
      children: [new TextRun({ children: [PageNumber.CURRENT], size: 18, color: GREY })] })] }) },
    children,
  }],
});

Packer.toBuffer(doc).then((buf) => {
  fs.writeFileSync('AntiCreep_Documentatie_Partea1.docx', buf);
  console.log('ok', buf.length);
});
