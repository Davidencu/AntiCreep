const fs=require('fs');
const {Document,Packer,Paragraph,TextRun,HeadingLevel,Table,TableRow,TableCell,WidthType,ShadingType,AlignmentType,LevelFormat,BorderStyle,ImageRun}=require('docx');
const W=9638;
const p=(t,o={})=>new Paragraph({spacing:{after:100},...o,children:[new TextRun(t)]});
const rich=(parts,o={})=>new Paragraph({spacing:{after:100},...o,children:parts.map(x=>new TextRun(x))});
const h1=t=>new Paragraph({heading:HeadingLevel.HEADING_1,children:[new TextRun(t)]});
const h2=t=>new Paragraph({heading:HeadingLevel.HEADING_2,children:[new TextRun(t)]});
const b=(t,l=0)=>new Paragraph({numbering:{reference:'bul',level:l},spacing:{after:40},children:[new TextRun(t)]});
const sec=t=>new Paragraph({spacing:{before:100,after:40},children:[new TextRun({text:t,bold:true})]});
const bd={style:BorderStyle.SINGLE,size:4,color:'BBBBBB'};
const borders={top:bd,bottom:bd,left:bd,right:bd};
function table(cols,head,rows){
  const cell=(t,w,hd)=>new TableCell({borders,width:{size:w,type:WidthType.DXA},margins:{top:60,bottom:60,left:100,right:100},
    shading:hd?{type:ShadingType.CLEAR,fill:'DCE6F1',color:'auto'}:undefined,
    children:[new Paragraph({children:[new TextRun({text:t,bold:hd,size:20})]})]});
  return new Table({width:{size:W,type:WidthType.DXA},columnWidths:cols,rows:[
    new TableRow({tableHeader:true,children:head.map((t,i)=>cell(t,cols[i],true))}),
    ...rows.map(r=>new TableRow({children:r.map((t,i)=>cell(t,cols[i],false))}))]});
}
const sp=()=>new Paragraph({spacing:{after:60},children:[]});
// Dimensiunile PNG se citesc din antetul IHDR, ca imaginile să-și păstreze proporțiile.
function img(file,width,caption,keepNext=true){
  const data=fs.readFileSync(file);
  const height=Math.round(width*data.readUInt32BE(20)/data.readUInt32BE(16));
  return [
    new Paragraph({alignment:AlignmentType.CENTER,spacing:{before:100,after:40},keepNext,children:[new ImageRun({type:'png',data,transformation:{width,height},altText:{title:caption,description:caption,name:file}})]}),
    new Paragraph({alignment:AlignmentType.CENTER,spacing:{after:160},children:[new TextRun({text:caption,italics:true,size:20})]})];
}

const c=[];
c.push(new Paragraph({alignment:AlignmentType.CENTER,spacing:{after:60},children:[new TextRun({text:'AntiCreep (Detectorul de Creeps)',bold:true,size:44})]}));
c.push(new Paragraph({alignment:AlignmentType.CENTER,spacing:{after:60},children:[new TextRun({text:'Detecția camerelor ascunse în spațiile de cazare folosind senzorii unui telefon mobil',italics:true,size:24})]}));
c.push(new Paragraph({alignment:AlignmentType.CENTER,spacing:{after:240},children:[new TextRun({text:'Documentație de proiect · Popa Tijana, Păun David',size:20,color:'555555'})]}));

// 1
c.push(h1('1. Introducere și descrierea proiectului'));
c.push(p('AntiCreep este o aplicație Android care ajută un utilizator aflat într-un spațiu de cazare (apartament închiriat, cameră de hotel) să verifice rapid dacă există indicii ale unei camere ascunse. Camerele miniaturale pot fi camuflate în detectoare de fum, încărcătoare, prize sau oglinzi, iar echipamentele profesionale de detecție sunt scumpe și greu de transportat. Aplicația folosește în schimb senzorii pe care telefonul îi are deja.'));
c.push(p('Scanarea este organizată ca o pâlnie, de la larg la îngust, ca utilizatorul să nu fie nevoit să scaneze fiecare colț al încăperii:'));
c.push(b('Triaj de rețea (de departe): aplicația caută în rețeaua Wi-Fi locală dispozitive care se comportă ca o cameră (porturi și servicii video, producători de camere). Rezultatul este un indiciu, nu o localizare: spune dacă merită o verificare atentă, nu unde este camera.'));
c.push(b('Scanare optică (de la câțiva metri): camera și blițul caută retroreflexia lentilelor (efectul „ochi de pisică”), iar în întuneric se caută emisia în infraroșu a camerelor cu vedere nocturnă.'));
c.push(b('Confirmare magnetică (de aproape): magnetometrul confirmă, la câțiva centimetri, prezența unui aparat electronic activ în zona suspectă.'));
c.push(p('Rezultatele sunt combinate într-un singur nivel de risc, pentru a reduce alarmele false pe care le dă fiecare metodă folosită separat. Toată procesarea se face local, pe telefon: imaginile și rapoartele nu părăsesc dispozitivul.'));
c.push(p('Aplicația este un instrument de verificare preliminară. Ea nu garantează că un spațiu este liber de dispozitive de supraveghere. În special, faptul că nu se găsește nimic în rețea nu înseamnă risc scăzut: o cameră poate înregistra pe card, poate folosi date mobile sau poate fi într-o rețea separată.'));
c.push(h2('1.1 Componentele telefonului folosite'));
c.push(p('Ecranul nu este un senzor, pentru că nu măsoară nimic despre mediu. El rămâne însă o componentă esențială, ca interfață. Componentele se împart astfel:'));
c.push(table([2000,2900,3238,1500],['Categorie','Componentă','Rol în proiect','Prioritate'],[
 ['Senzor','Camera spate (senzor de imagine)','Retroreflexie, detecția lentilelor, imaginea zonei suspecte','principal'],
 ['Senzor','Radio Wi-Fi','Triajul de rețea; scanarea SSID-urilor de camere, cu puterea semnalului (RSSI)','principal'],
 ['Senzor','Magnetometru','Confirmarea de aproape a electronicii active','secundar'],
 ['Senzor','Camera frontală','Test în infraroșu (prinde adesea mai bine LED-urile IR)','util'],
 ['Senzor','Giroscop și accelerometru','Verifică schimbarea unghiului (punctul unei lentile dispare la altă înclinare) și mișcarea prea rapidă','util'],
 ['Senzor','Senzor de lumină ambientală','Verifică dacă încăperea este destul de întunecată pentru testele optice','util'],
 ['Senzor','Radio Bluetooth (BLE)','Triaj suplimentar','opțional'],
 ['Actuator','Blițul (torch)','Sursă de lumină controlată, care provoacă retroreflexia lentilei','principal'],
 ['Actuator','Vibrația (Vibrator)','Avertizare tactilă când nivelul de risc este ridicat','principal'],
 ['Interfață','Ecranul (afișaj și touch)','Instrucțiuni, indicatori în timp real, rezultat, rapoarte','principal'],
]));
c.push(sp());
c.push(rich([{text:'Criterii de succes. ',bold:true},'Proiectul este considerat reușit dacă: (1) aplicația detectează în scenariile de test dispozitivele plasate (camere în rețea și lentile); (2) combinarea modulelor reduce alarmele false față de fiecare modul luat separat; (3) un utilizator fără pregătire tehnică poate parcurge scanarea fără ajutor; (4) aplicația rulează fluid pe un telefon Android obișnuit.']));

c.push(...require('./motivation.js')({h2,p,rich,b,table,sp}));
c.push(...require('./sota.js')({h2,p,rich,b,table,sp}));

// 2
c.push(h1('2. Specificații de proiect'));
c.push(h2('2.1 Specificații funcționale'));
c.push(table([900,5738,3000],['Cod','Cerință','Componentă folosită'],[
 ['F1','Aplicația ghidează utilizatorul pas cu pas: pregătire, triaj de rețea, scanare optică, confirmare magnetică, rezultat.','Ecran'],
 ['F2','Triaj Wi-Fi/LAN: ping pe subrețeaua curentă, apoi pe fiecare adresă activă porturile 554 și 8554 (RTSP), 80, 8080 și 8081 (HTTP); descoperirea serviciilor prin mDNS/NSD (_rtsp._tcp, _http._tcp), SSDP și WS-Discovery (UDP 3702, folosit de camerele ONVIF); producătorul din prefixul MAC (OUI), când este disponibil.','Radio Wi-Fi'],
 ['F3','Confirmarea unei camere în rețea: pe porturile HTTP se cer căi uzuale (/video, /mjpeg, /snapshot.jpg, /live). Un răspuns de tip multipart/x-mixed-replace sau image/jpeg înseamnă un flux video, deci aproape sigur o cameră.','Radio Wi-Fi'],
 ['F4','Scanarea rețelelor Wi-Fi după SSID-uri de camere în mod punct de acces (de tipul „IPC-…”, „YI-…”), cu puterea semnalului, ca utilizatorul să se poată apropia de sursă.','Radio Wi-Fi'],
 ['F5','După triaj, aplicația propune o listă de zone prioritare (detector de fum, încărcătoare USB, ceas, priză, oglindă, televizor, router), pe care utilizatorul le bifează pe măsură ce le verifică.','Ecran'],
 ['F6','Retroreflexie: blițul se aprinde controlat; se compară un cadru cu blițul stins și unul cu blițul aprins, iar din diferența lor se păstrează doar punctele mici, foarte intense și rotunde. Se produce un scor optic S_o în [0, 1].','Cameră spate, bliț'],
 ['F7','Emisie în infraroșu: în încăperea întunecată se caută pete luminoase albe-violet, opțional cu camera frontală.','Cameră frontală'],
 ['F8','Verificarea condițiilor de scanare: avertizare dacă încăperea este prea luminată, dacă telefonul se mișcă prea repede sau dacă unghiul nu a fost schimbat la verificarea unui punct suspect.','Senzor de lumină, giroscop, accelerometru'],
 ['F9','Confirmare magnetică de aproape: calibrare pe fundalul încăperii, filtrare, prag adaptiv și un scor magnetic S_m în [0, 1].','Magnetometru'],
 ['F10','Fuziune: nivelul de risc (scăzut, mediu, ridicat) se obține din câte module fizice semnalează și din indiciul de rețea (vezi 2.3).','Software'],
 ['F11','Rezultatul afișează nivelul de risc, scorurile, motivul nivelului, imaginea zonei suspecte cu chenar roșu pe punctele găsite și o recomandare de pași următori.','Ecran'],
 ['F12','Rapoarte (CRUD): raportul se creează din ecranul de rezultat (nume, notă), apare în Istoric, numele și nota se pot modifica, iar raportul se poate șterge, cu confirmare. Rapoartele sunt stocate local, în SQLite.','Software'],
 ['F13','Procesarea rulează local, fără server. Scanarea de rețea se face doar în rețeaua locală la care este conectat utilizatorul.','Software'],
 ['F14','Opțional: scanare BLE după dispozitive cu nume generice sau suspecte.','Radio Bluetooth'],
 ['F15','Opțional: rețea convoluțională pentru recunoașterea lentilelor, adăugată doar după ce detectorul clasic funcționează.','Cameră spate'],
]));
c.push(sp());
c.push(h2('2.2 Specificații de design'));
c.push(b('Interfață simplă, cu un singur flux principal: pornești scanarea, urmezi instrucțiunile, vezi rezultatul.'));
c.push(b('Indicatorul de risc folosește culori (verde, galben, roșu) însoțite de text, ca să nu depindă doar de culoare.'));
c.push(b('Instrucțiunile apar pe ecran în timpul scanării (de exemplu „mișcă lent telefonul de-a lungul peretelui”).'));
c.push(b('Informare clară înainte de scanare: aplicația este o verificare preliminară, nu o garanție.'));
c.push(b('Fiecare permisiune este explicată înainte de a fi cerută (de exemplu, de ce este nevoie de locație pentru scanarea Wi-Fi și BLE), altfel utilizatorii o refuză.'));
c.push(b('Rezultatul spune de ce s-a ajuns la un nivel (de exemplu „cameră confirmată în rețea și punct luminos de tip lentilă”).'));
c.push(h2('2.3 Specificații tehnice'));
c.push(table([2600,7038],['Aspect','Specificație'],[
 ['Platformă','Android, aplicație nativă în Kotlin, interfață în Jetpack Compose. minSdk 24, targetSdk 37.'],
 ['Modul de rețea','Scanare cu corutine și timeout scurt pe fiecare adresă; porturi 554, 8554, 80, 8080, 8081; mDNS/NSD, SSDP, WS-Discovery; cereri HTTP pe căile uzuale ale fluxurilor video; listă locală de prefixe OUI ale producătorilor de camere (Hikvision, Dahua, Wyze, Espressif, Tuya etc.). Rezultatul este indiciul de rețea R: nimic, dispozitiv suspect sau flux video confirmat.'],
 ['Modul optic','CameraX ImageAnalysis, planul de luminanță (Y) din YUV_420_888, strategia KEEP_ONLY_LATEST. Se analizează 3–5 cadre pe secundă, suficient pentru efectul „ochi de pisică”, fără supraîncălzire. Bufferele se prealocă și se refolosesc între cadre, ca să nu încarce colectorul de memorie. Detectorul este cod propriu în Kotlin, fără OpenCV.'],
 ['Modul magnetometru','Calibrare de 3 secunde pe fundalul încăperii, filtru trece-jos, prag adaptiv max(3·abatere standard, 3 µT), scor în [0, 1]. Este folosit ca pas de confirmare de aproape, nu ca scanare largă.'],
 ['Fuziune','Fiecare modul fizic (optic, magnetic) semnalează când scorul lui depășește pragul; n este numărul modulelor care semnalează. n = 0 și fără indiciu de rețea: risc scăzut. n = 1, sau doar indiciu de rețea: risc mediu. n = 2, sau n = 1 împreună cu un indiciu de rețea: risc ridicat. Indiciul de rețea poate doar să ridice nivelul, niciodată să îl coboare.'],
 ['Permisiuni','CAMERA; INTERNET, ACCESS_WIFI_STATE, ACCESS_NETWORK_STATE, CHANGE_WIFI_MULTICAST_STATE pentru triaj; NEARBY_WIFI_DEVICES (Android 13+) și ACCESS_FINE_LOCATION pentru scanarea rețelelor Wi-Fi; BLUETOOTH_SCAN pentru BLE (opțional).'],
 ['Limitări Android','Din Android 10 tabela ARP (/proc/net/arp) nu mai poate fi citită, deci dispozitivele se găsesc prin sondare activă, nu pasiv. Scanările Wi-Fi sunt limitate la aproximativ 4 la 2 minute în prim-plan. Multe hoteluri folosesc izolarea clienților, care blochează triajul. Camerele fără rețea (doar card SD) sau pe date mobile nu pot fi văzute.'],
 ['Rețea neuronală (opțional)','Arhitectură ușoară pentru mobil (MobileNetV3-small sau YOLOv8-nano), antrenată în PyTorch și exportată în TensorFlow Lite cu cuantizare INT8. Set de date cu exemple pozitive și negative dificile (LED-uri, șuruburi, orificii), cu augmentări de iluminare, rotație și zgomot.'],
 ['Confidențialitate','Procesare locală; rapoartele și imaginile rămân pe dispozitiv; scanarea de rețea doar în rețeaua locală.'],
 ['Evaluare','Rata de detecție, rata de alarme false, timpul de scanare și consumul de baterie, măsurate după protocolul din secțiunea 6.'],
]));
c.push(sp());
c.push(h2('2.4 Machete (mockups)'));
c.push(p('Machetele de mai jos sunt wireframe-uri de fidelitate scăzută ale celor 10 ecrane principale (ecranul Rețele Wi-Fi de cameră nu are încă o machetă), în ordinea în care apar în aplicație: pregătire, triaj de rețea, scanare optică, confirmare magnetică, rezultat, apoi rapoartele, setările și ghidul. Ele arată structura și elementele fiecărui ecran, nu aspectul final; secțiunea 3 descrie ecranele în detaliu.'));
c.push(...img('fig_macheta1.png',600,'Figura 1. Wireframe: Start, Pregătire, Triaj de rețea',false));
c.push(...img('fig_macheta2.png',600,'Figura 2. Wireframe: Scanare optică, Scanare magnetică, Rezultat',false));
c.push(...img('fig_macheta3.png',600,'Figura 3. Wireframe: Istoric, Detalii raport, Setări, Ghid și Despre',false));

// 3
c.push(h1('3. Descrierea funcționalităților'));
c.push(p('Structura aplicației, pe ecrane și funcționalități:'));
c.push(sec('1. Ecran de start'));
c.push(b('La fiecare pornire, o fereastră de avertizare: aplicația nu garantează 100% că găsește o cameră; se închide cu „Am înțeles”',1));
c.push(b('Buton „Începe scanarea”',1));c.push(b('Acces la Istoric rapoarte, Setări, Ghid și Despre, Rețele Wi-Fi de cameră și Dispozitive Bluetooth',1));
c.push(sec('2. Pregătire'));
c.push(b('Avertisment: aplicația este o verificare preliminară, nu o garanție',1));
c.push(b('Sfaturi: scoate husa cu magneți, stai departe de aparate la calibrare, stinge lumina, mișcă telefonul lent',1));
c.push(b('Explicarea și cererea permisiunilor (cameră, Wi-Fi, locație)',1));
c.push(b('Verificarea luminii din încăpere, cu senzorul de lumină (valoare în lucși și un mesaj); confirmarea „Am citit și am înțeles”',1));
c.push(sec('3. Triaj de rețea (radio Wi-Fi + ecran)'));
c.push(b('Scanarea rulează automat, cu bară de progres',1));
c.push(b('Lista dispozitivelor găsite: adresă, producător, porturi și servicii, marcajul „cameră confirmată” când răspunde un flux video',1));
c.push(b('Rețelele Wi-Fi de tip cameră, cu puterea semnalului',1));
c.push(b('Lista zonelor prioritare, cu bife',1));
c.push(sec('4. Scanare optică (cameră + bliț + ecran)'));
c.push(b('Previzualizare video; blițul alternează stins și aprins',1));
c.push(b('Chenar roșu pe punctele de retroreflexie; mod infraroșu cu camera frontală (puncte albe sau violet într-o încăpere întunecată; avertizare dacă e prea multă lumină)',1));
c.push(b('Instrucțiuni de unghi și distanță (30–50 cm); avertizare dacă încăperea este prea luminată',1));
c.push(sec('5. Confirmare magnetică (magnetometru + ecran)'));
c.push(b('Calibrare de 3 secunde, cu telefonul nemișcat',1));
c.push(b('Indicator în timp real al câmpului și al anomaliei, la apropierea de zonele suspecte',1));
c.push(sec('6. Rezultat'));
c.push(b('Nivel de risc (scăzut / mediu / ridicat), scorul fiecărui modul și motivul nivelului',1));
c.push(b('Imaginea zonei suspecte, cu chenar roșu; recomandare de pași următori',1));
c.push(b('Salvarea raportului, cu nume și notă',1));
c.push(b('Vibrație (actuator) când nivelul de risc este ridicat, dacă este activată în Setări',1));
c.push(sec('7. Istoric rapoarte'));
c.push(b('Lista rapoartelor salvate, cele mai noi primele, cu data și nivelul de risc',1));
c.push(sec('8. Detalii raport'));
c.push(b('Toate datele raportului, inclusiv imaginea zonei suspecte',1));
c.push(b('Modificarea numelui și a notei; ștergerea raportului, cu confirmare',1));
c.push(sec('9. Setări'));
c.push(b('Comutator pentru vibrația la risc ridicat',1));
c.push(b('Prag de semnalare reglabil între 0,30 și 0,80, cu revenire la valoarea implicită 0,50',1));
c.push(b('Ștergerea întregului istoric, cu confirmare',1));
c.push(sec('10. Ghid și Despre'));
c.push(b('Explicația principiilor de detecție, limitările aplicației și informații despre proiect',1));
c.push(sec('11. Rețele Wi-Fi de cameră'));
c.push(b('Listează rețelele Wi-Fi din jur cu puterea semnalului; cele cu nume de cameră („IPC-…”, „YI-…”, „Camera-…”) apar primele',1));
c.push(b('Nu intră în nivelul de risc: o rețea cu nume de cameră poate fi a unui vecin. Android limitează scanările la 4 la fiecare 2 minute',1));
c.push(sec('12. Dispozitive Bluetooth'));
c.push(b('Scanează 8 secunde dispozitivele Bluetooth Low Energy din jur, cu puterea semnalului; cele cu nume de cameră apar primele, cele fără nume la final',1));
c.push(b('Nu intră în nivelul de risc: majoritatea camerelor ascunse folosesc Wi-Fi, iar numele Bluetooth pot înșela',1));
c.push(h2('3.1 Stadiul implementării'));
c.push(p('Tabelul de mai jos arată ce funcționează deja în aplicație și ce urmează. Codul compilează și are 164 de teste unitare care trec; senzorii au fost verificați pe un telefon Android, dar acuratețea detecției nu a fost măsurată, iar triajul de rețea nu are încă o verificare într-o rețea reală.'));
c.push(table([3800,1700,4138],['Funcționalitate','Stare','Observații'],[
 ['Start, Pregătire, Triaj de rețea, Scanare optică, Confirmare magnetică, Rezultat','implementat','12 ecrane în total, cu Istoric, Detalii raport, Setări, Ghid, Rețele Wi-Fi de cameră și Dispozitive Bluetooth'],
 ['Magnetometru: calibrare, filtru, prag adaptiv, scor','implementat','Pragurile se reglează după testele pe telefon'],
 ['Retroreflexie prin diferența dintre cadre (F6)','implementat','Blițul clipește (500 ms aprins, 500 ms stins); rămâne și modul cu un singur cadru'],
 ['Filtre pentru alarme false la scanarea optică','implementat','Se resping becurile (deja luminoase fără bliț) și sclipirile pe fond luminos; chenarele apropiate se unesc; se confirmă doar punctele care rămân în același loc'],
 ['Imaginea zonei suspecte, cu chenar roșu','implementat','Salvată și în raport'],
 ['Rapoarte CRUD în SQLite','implementat','Creare, listare, editare, ștergere'],
 ['Fuziune: module fizice și indiciul de rețea R','implementat','Rețeaua poate doar să ridice nivelul; un triaj incomplet nu îl coboară'],
 ['Triaj de rețea: ping, porturi 554, 8554, 80, 8080, 8081 și mDNS (_rtsp, _http)','implementat','Routerul este exclus; dispozitivele suspecte se salvează în raport'],
 ['Semne de cameră în rețea: antetul Server, titlul paginii, flux MJPEG, nume mDNS','implementat','Un port web singur nu face dispozitivul suspect (imprimante, televizoare); doar un port RTSP sau un semn clar de cameră'],
 ['Rezultat neconcludent când scanarea e incompletă','implementat','Scanare optică sub 10 cadre sau magnetometru necalibrat: „risc scăzut” devine „neconcludent”; fără nicio scanare fizică raportul nu se salvează'],
 ['Marcarea rapoartelor din modul demonstrație','implementat','Eticheta DEMO în ecranul Rezultat, în Istoric și în Detalii'],
 ['Verificarea fluxului video HTTP pe căile /video, /mjpeg, /snapshot.jpg, /live (F3)','implementat','Un răspuns multipart/x-mixed-replace sau image/jpeg este semn de cameră'],
 ['Scanarea rețelelor Wi-Fi după nume de cameră, cu puterea semnalului (F4)','implementat','Ecran separat, din Start; nu intră în nivelul de risc; Android limitează scanările'],
 ['SSDP (UPnP) și WS-Discovery (ONVIF) în triajul de rețea (F2)','implementat','Dispozitivele răspund direct la telefon; un răspuns ONVIF face dispozitivul suspect, iar descrierea UPnP se citește ca să se găsească nume de cameră'],
 ['Producătorul din adresa MAC (OUI)','nu se poate','De la Android 10, aplicațiile nu mai pot citi adresele MAC ale altor dispozitive'],
 ['Testul în infraroșu cu camera frontală (F7)','implementat','Al treilea mod al scanării optice: în încăpere întunecată, puncte mici, rotunde, foarte luminoase; violet scor întreg, alb 0,7; merge doar fără filtru IR; intră în scorul optic'],
 ['Senzor de lumină (F8)','implementat','Pe ecranul Pregătire'],
 ['Giroscop și accelerometru: mișcare prea rapidă (F8)','implementat','Avertizare pe scanarea optică; cadrele mișcate sunt ignorate'],
 ['Verificarea unghiului la un punct suspect (F8)','implementat','Înclinare de 15–25° măsurată cu giroscopul: lentila slăbește sau dispare, un LED rămâne'],
 ['Zone prioritare cu bife','implementat','8 zone obișnuite pe scanarea optică; cele bifate și cele rămase apar în raport'],
 ['Vibrație la risc ridicat','implementat','Se poate opri din Setări'],
 ['Ecranul Setări (prag, vibrație, ștergere istoric)','implementat','Pragul se aplică scanărilor noi'],
 ['Ordinea pașilor: rețea, optic, magnetic','implementat','Confirmarea magnetică vine la zonele găsite optic'],
 ['Ghid și Despre','implementat','Metodele, limitările, ce faceți dacă găsiți ceva și informații despre proiect'],
 ['Rețeaua neuronală pentru lentile (F15)','parțial','Făcute: colectarea datelor din aplicație, scriptul de antrenare (MobileNetV3-small, transfer learning, export TFLite INT8) și rularea în aplicație cu LiteRT. Lipsește modelul antrenat, care cere date reale; fără el aplicația folosește doar detectorul clasic'],
 ['Scanare Bluetooth Low Energy (F14)','implementat','Ecran separat, din Start: dispozitivele din jur cu puterea semnalului; numele de cameră apar primele; nu intră în nivelul de risc'],
]));
c.push(sp());

// 4
c.push(h1('4. Căi de utilizator și user stories'));
c.push(h2('4.1 Roluri'));
c.push(table([2400,7238],['Rol','Descriere'],[
 ['Utilizator (turist / chiriaș)','Persoana care verifică un spațiu de cazare. Este rolul principal și nu necesită cunoștințe tehnice.'],
 ['Utilizator avansat','Vrea să vadă scorurile detaliate ale modulelor și dispozitivele din rețea și să păstreze rapoarte pentru comparație.'],
]));
c.push(sp());
c.push(h2('4.2 User stories'));
c.push(table([900,2000,3638,3100],['Cod','Ca…','Pot / vreau să…','Pentru ca…'],[
 ['U1','Utilizator','pornesc o scanare cu un singur buton','să nu am nevoie de cunoștințe tehnice'],
 ['U2','Utilizator','primesc instrucțiuni pe ecran în timpul scanării','să știu cum să mișc telefonul'],
 ['U3','Utilizator','înțeleg de ce aplicația îmi cere permisiuni','să le acord fără teamă'],
 ['U4','Utilizator','aflu dacă în rețeaua Wi-Fi există dispozitive de tip cameră','să știu dacă merită o verificare atentă'],
 ['U5','Utilizator','primesc o listă de locuri de verificat','să nu scanez fiecare colț al încăperii'],
 ['U6','Utilizator','sunt avertizat când lumina din cameră încurcă scanarea','rezultatul optic să fie corect'],
 ['U7','Utilizator','calibrez telefonul înainte de confirmarea magnetică','rezultatele magnetice să fie corecte'],
 ['U8','Utilizator','văd un nivel de risc simplu (verde, galben, roșu) și motivul lui','să înțeleg rapid rezultatul'],
 ['U9','Utilizator','văd pe imagine zona suspectă încadrată','să știu unde să verific cu atenție'],
 ['U10','Utilizator','știu că imaginile rămân pe telefon','să îmi păstrez confidențialitatea'],
 ['U11','Utilizator','citesc limitările aplicației','să nu mă bazez pe ea ca pe o garanție'],
 ['U12','Utilizator avansat','văd scorul fiecărui modul și dispozitivele din rețea','să înțeleg de ce a apărut o avertizare'],
 ['U13','Utilizator avansat','salvez, redenumesc și șterg rapoarte','să compar mai multe încăperi sau locuințe'],
]));
c.push(p('Format: „Ca <tip de utilizator>, pot <obiectiv>, pentru ca <motiv>”.',{spacing:{before:80,after:100}}));
c.push(h2('4.3 Harta căii utilizatorului'));
c.push(table([1500,1600,1600,1650,1650,1638],['','1. Pregătire','2. Triaj rețea','3. Scanare optică','4. Confirmare magnetică','5. Rezultat'],[
 ['Acțiunea utilizatorului','Citește avertismentul, acordă permisiunile','Așteaptă scanarea, citește lista de zone','Verifică zonele cu blițul, în întuneric','Apropie telefonul de zonele suspecte','Citește riscul, salvează raportul'],
 ['Componenta folosită','Ecran, senzor de lumină','Radio Wi-Fi, ecran','Cameră, bliț, giroscop, ecran','Magnetometru, ecran','Ecran'],
 ['User stories','U1, U3, U6, U11','U4, U5, U12','U2, U6, U9','U2, U7','U8, U9, U10, U13'],
]));
c.push(h2('4.4 User story detaliat: scanarea unei camere de cazare'));
c.push(rich([{text:'Povestea (U1 + U4 + U5 + U8 + U9). ',bold:true},'Ca turist care a închiriat un apartament, pot scana camera cu telefonul meu și primesc un nivel de risc clar, împreună cu locurile de verificat, pentru ca să știu dacă trebuie să verific mai atent anumite obiecte înainte să mă instalez.']));
c.push(table([2300,7338],['Element','Descriere'],[
 ['Actor','Utilizator (turist / chiriaș)'],
 ['Precondiții','Aplicația este instalată; telefonul este conectat la rețeaua Wi-Fi a locuinței; telefonul are cameră, bliț și magnetometru; încăperea poate fi întunecată.'],
 ['Declanșator','Utilizatorul apasă „Începe scanarea”.'],
 ['Rezultat','Utilizatorul vede nivelul de risc, motivul lui și imaginea zonei suspecte, iar raportul poate fi salvat local.'],
]));
c.push(sp());
c.push(sec('Scenariul principal'));
c.push(b('Utilizatorul apasă „Începe scanarea”; ecranul afișează avertismentul, sfaturile și explicația permisiunilor.'));
c.push(b('Utilizatorul acordă permisiunile; aplicația pornește triajul de rețea și afișează dispozitivele găsite și lista zonelor prioritare.'));
c.push(b('Utilizatorul stinge lumina; aplicația trece la scanarea optică, iar utilizatorul îndreaptă camera spre zonele din listă.'));
c.push(b('Modulul optic compară cadrele cu blițul stins și aprins și încadrează cu roșu punctele de tip lentilă.'));
c.push(b('Utilizatorul apropie telefonul de zonele suspecte; după calibrare, magnetometrul confirmă sau nu un aparat activ.'));
c.push(b('Aplicația calculează nivelul de risc din modulele care semnalează și din indiciul de rețea și afișează rezultatul.'));
c.push(b('Utilizatorul salvează raportul, cu un nume și o notă; raportul rămâne pe telefon.'));
c.push(sec('Scenarii alternative'));
c.push(b('Permisiunile pentru rețea sunt refuzate sau rețeaua izolează clienții: triajul se marchează „incomplet”, iar scanarea continuă cu modulele fizice. Nivelul nu este coborât din acest motiv.'));
c.push(b('Încăperea este prea luminată: scanarea optică afișează o avertizare și cere stingerea luminii.'));
c.push(b('Calibrarea eșuează (câmp magnetic instabil): ecranul cere utilizatorului să se îndepărteze de aparate și să repete calibrarea.'));
c.push(b('Nicio anomalie: se afișează risc scăzut, cu mențiunea că rezultatul nu garantează absența dispozitivelor.'));
c.push(b('Utilizatorul oprește scanarea înainte de final: rezultatele parțiale nu se salvează ca raport complet.'));
c.push(sec('Criterii de acceptare'));
c.push(table([1000,2900,2900,2838],['Cod','Dat fiind…','Când…','Atunci…'],[
 ['A1','permisiunile pentru rețea sunt acordate','se termină triajul','se afișează dispozitivele găsite și indiciul de rețea'],
 ['A2','un dispozitiv din rețea răspunde cu un flux video (multipart/x-mixed-replace sau image/jpeg)','se termină triajul','dispozitivul este marcat „cameră confirmată”'],
 ['A3','triajul nu poate rula (permisiune refuzată, rețea izolată)','se calculează rezultatul','triajul apare ca incomplet și nivelul nu este coborât'],
 ['A4','scanarea optică rulează într-o încăpere semi-întunecată','camera vede o lentilă la aproximativ 1 m, iluminată de bliț','lentila este încadrată cu roșu'],
 ['A5','încăperea este prea luminată','începe scanarea optică','se afișează o avertizare'],
 ['A6','calibrarea s-a încheiat cu succes','telefonul se apropie de un aparat activ','apare anomalia, peste pragul adaptiv'],
 ['A7','niciun modul fizic nu semnalează și nu există indiciu de rețea','se calculează rezultatul','nivelul este scăzut, cu mențiunea de limitare'],
 ['A8','un singur modul fizic semnalează, sau există doar indiciu de rețea','se calculează rezultatul','nivelul este mediu (avertizare)'],
 ['A9','ambele module fizice semnalează, sau unul semnalează și există indiciu de rețea','se calculează rezultatul','nivelul este ridicat'],
 ['A10','scanarea s-a încheiat','utilizatorul salvează, redenumește sau șterge raportul','modificarea apare în Istoric'],
]));
c.push(h2('4.5 Diagrame'));
c.push(p('Cerințele sunt descrise prin cinci diagrame, alese ca să acopere toate cele trei categorii: comportament („cum”) prin use-case, sequence și activity, structură („ce”) prin class și funcțiile de prelucrare a datelor prin data-flow.'));
c.push(h2('Diagrama use-case'));
c.push(p('Arată funcționalitățile văzute din perspectiva actorilor. Cazurile principale (verde) sunt cele pe care testele trebuie să le acopere în primul rând; cele secundare (galben) completează aplicația. Pornirea scanării include triajul de rețea, scanarea optică și confirmarea magnetică. Editarea și ștergerea extind consultarea istoricului, iar scanarea BLE extinde, opțional, triajul. Utilizatorul avansat moștenește toate cazurile utilizatorului.'));
c.push(...img('fig_usecase.png',470,'Figura 4. Diagrama use-case'));
c.push(h2('Diagrama de secvență'));
c.push(p('Arată, în ordine cronologică, interacțiunea dintre utilizator, ecran și module în scenariul principal: triajul de rețea, scanarea optică, confirmarea magnetică și fuziunea.'));
c.push(...img('fig_secventa.png',500,'Figura 5. Diagrama de secvență a scanării'));
c.push(h2('Diagrama de activitate'));
c.push(p('Arată fluxul scanării și modul în care se obține nivelul de risc din numărul modulelor fizice care semnalează (n) și din indiciul de rețea (R).'));
c.push(...img('fig_activitate.png',440,'Figura 6. Diagrama de activitate a scanării'));
c.push(h2('Diagrama de clase'));
c.push(p('Arată structura aplicației: clasele, atributele și operațiile lor, precum și relațiile dintre ele. Cele trei module de detecție (rețea, magnetometru, viziune) implementează aceeași interfață, deci triajul de rețea se adaugă fără restructurarea aplicației. Repozitoriul de rapoarte oferă cele patru operații CRUD peste baza de date SQLite.'));
c.push(...img('fig_clase.png',470,'Figura 7. Diagrama de clase'));
c.push(h2('Diagrama de flux de date'));
c.push(p('Arată cum circulă datele între senzori, procese și stocare (diagrama de nivel 1). Triajul de rețea (0.0) trimite sonde în rețeaua locală și folosește lista locală de producători (D3); indiciul rezultat ajunge la fuziune. Datele salvate rămân doar în stocarea locală D1.'));
c.push(...img('fig_dfd.png',600,'Figura 8. Diagrama de flux de date'));

// 5
c.push(h1('5. Tech stack'));
c.push(p('Stack-ul de mai jos este derivat din cerințele funcționale (secțiunea 2.1).'));
c.push(h2('5.1 De la funcții la cerințe de dezvoltare'));
c.push(table([2300,3700,3638],['Funcție','Cerință de dezvoltare','Instrument'],[
 ['Triaj de rețea (F2, F3)','Ping și porturi pe zeci de adrese în paralel, descoperire de servicii, cereri HTTP scurte','Corutine Kotlin, java.net (InetAddress, Socket), HttpURLConnection, NsdManager, multicast pentru SSDP și WS-Discovery'],
 ['SSID-uri de camere (F4)','Lista rețelelor Wi-Fi din jur, cu puterea semnalului','WifiManager (scanResults)'],
 ['Producător din MAC (F2)','Căutarea prefixului într-o listă locală','Fișier cu prefixe OUI în assets'],
 ['Previzualizare și captură (F6, F7, F11)','Flux video în timp real, acces la planul Y al cadrelor','CameraX (Preview, ImageAnalysis)'],
 ['Controlul blițului (F6)','Bliț în regim continuu, alternat stins și aprins','CameraX (enableTorch)'],
 ['Avertizare prin vibrație','Vibrație cu pattern la nivel de risc ridicat','Vibrator, VibrationEffect (permisiunea VIBRATE)'],
 ['Retroreflexie și infraroșu (F6, F7)','Diferența dintre cadre, componente conexe, filtre de mărime și formă','Cod propriu în Kotlin'],
 ['Condiții de scanare (F8)','Nivelul luminii, rotația și mișcarea telefonului','SensorManager (lumină, giroscop, accelerometru)'],
 ['Câmpul magnetic (F9)','Citire pe 3 axe la zeci de Hz, calibrare, filtru, prag adaptiv','SensorManager (câmp magnetic), cod propriu în Kotlin'],
 ['Fuziunea (F10)','Praguri pe module și regula nivelului cu indiciul de rețea','Cod propriu în Kotlin'],
 ['Interfața (F1, F5, F11)','Ecrane, navigare, instrucțiuni și chenare pe imagine','Jetpack Compose, Material 3'],
 ['Rapoarte (F12)','Creare, listare, editare și ștergere locale, cu imaginea zonei suspecte','SQLite (SQLiteOpenHelper), operații pe Dispatchers.IO'],
 ['BLE (F14, opțional)','Scanarea dispozitivelor BLE din jur','BluetoothLeScanner'],
 ['Rețea neuronală (F15, opțional)','Antrenare și inferență pe telefon','PyTorch pentru antrenare, TensorFlow Lite INT8 pe telefon'],
 ['Testare','Teste pentru logica de procesare, fuziune și validare','JUnit, kotlinx-coroutines-test; teste pe un telefon Android real'],
]));
c.push(sp());
c.push(h2('5.2 Rezumatul stack-ului'));
c.push(table([2300,7338],['Domeniu','Tehnologii și rolul lor'],[
 ['Aplicația mobilă','Kotlin și Android Studio. Jetpack Compose pentru interfață, CameraX pentru cameră și bliț, SensorManager pentru senzori, java.net, NsdManager și WifiManager pentru triaj, SQLite pentru rapoarte, Gradle pentru build.'],
 ['Învățare automată (opțional)','Python, PyTorch (antrenare), export în TensorFlow Lite cu cuantizare INT8, NumPy și OpenCV pentru pregătirea datelor, scikit-learn pentru metrici.'],
 ['Backend','Niciunul. Procesarea este locală, fără server și fără transmiterea imaginilor, conform F13.'],
 ['Design','Wireframe-urile din acest document sunt ilustrative; aspectul final este cel din aplicație.'],
 ['Alte instrumente','Git și GitHub (repozitoriul AntiCreep) pentru versionare; JUnit pentru teste; un telefon Android real pentru verificare.'],
]));
c.push(sp());
c.push(p('Observație: valorile magnetometrului și ale camerei diferă între telefoane, de aceea calibrarea și pragurile adaptive fac parte din aplicație, nu din configurarea unui telefon anume.'));

// 6
c.push(h1('6. Testare'));
c.push(p('Ca aplicația să detecteze camere reale, nu doar să arate bine, fiecare modul se testează pe ținte reale, înaintea oricărei rețele neuronale.'));
c.push(h2('6.1 Ținte de test'));
c.push(table([2300,7338],['Ce se testează','Țintă'],[
 ['Triaj de rețea','Un telefon vechi cu o aplicație de tip „IP Webcam” (pornește RTSP și HTTP) sau o placă ESP32-CAM'],
 ['Retroreflexie','Orice lentilă: cameră web, telefon vechi, ESP32-CAM, aparat foto'],
 ['Infraroșu','O cameră de supraveghere cu IR sau, mai simplu, telecomanda televizorului (LED-ul se vede pe camera frontală)'],
 ['Confirmare magnetică','Un încărcător, un router sau o cameră alimentată'],
 ['Negative (alarme false)','Prize, detector de fum fără cameră, LED-uri de la router, șuruburi, mânere lucioase, oglinzi'],
]));
c.push(sp());
c.push(h2('6.2 Protocol'));
c.push(b('Câte 10 încercări pe fiecare scenariu, în încăperi diferite și cu lumină diferită.'));
c.push(b('Se notează rata de detecție (câte ținte au fost găsite) și rata de alarme false (câte negative au fost semnalate).'));
c.push(b('Rezultatele dau direct criteriile de succes (1) și (2) din secțiunea 1 și arată ce prag trebuie reglat.'));
c.push(h2('6.3 Ordinea de lucru'));
c.push(table([900,4400,4338],['Pas','Ce se face','Gata când'],[
 ['1','Triaj de rețea, cu ținta de test','ținta este găsită în 10 din 10 încercări'],
 ['2','Retroreflexie prin diferența dintre cadre','o lentilă este încadrată la aproximativ 1 m, în încăpere semi-întunecată'],
 ['3','Fuziunea cu indiciul de rețea și ecranul de rezultat','aplicația poate fi demonstrată pe o cameră reală'],
 ['4','Infraroșu, senzorul de lumină, giroscopul, Ghid','avertizările apar în condițiile potrivite'],
 ['5','Rețeaua neuronală și BLE, doar dacă rămâne timp','modelul reduce alarmele false față de detectorul clasic'],
]));

const doc=new Document({
 styles:{default:{document:{run:{font:'Calibri',size:22}}},
  paragraphStyles:[
   {id:'Heading1',name:'Heading 1',basedOn:'Normal',next:'Normal',quickFormat:true,run:{size:30,bold:true,color:'1F3864'},paragraph:{spacing:{before:280,after:120},outlineLevel:0}},
   {id:'Heading2',name:'Heading 2',basedOn:'Normal',next:'Normal',quickFormat:true,run:{size:25,bold:true,color:'2F5496'},paragraph:{spacing:{before:180,after:80},outlineLevel:1}}]},
 numbering:{config:[{reference:'bul',levels:[
  {level:0,format:LevelFormat.BULLET,text:'•',alignment:AlignmentType.LEFT,style:{paragraph:{indent:{left:540,hanging:270}}}},
  {level:1,format:LevelFormat.BULLET,text:'–',alignment:AlignmentType.LEFT,style:{paragraph:{indent:{left:1080,hanging:270}}}}]}]},
 sections:[{properties:{page:{size:{width:11906,height:16838},margin:{top:1134,bottom:1134,left:1134,right:1134}}},children:c}]});
Packer.toBuffer(doc).then(buf=>fs.writeFileSync('Detectorul-de-Creeps-Documentatie.docx',buf));
