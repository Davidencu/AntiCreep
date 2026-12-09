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
c.push(p('Scanarea are trei pași, de la larg la îngust, ca utilizatorul să nu fie nevoit să scaneze fiecare colț al încăperii:'));
c.push(b('Triaj de rețea (de departe): aplicația caută în rețeaua Wi-Fi locală dispozitive care se comportă ca o cameră (porturi și servicii video deschise). Rezultatul este un indiciu, nu o localizare.'));
c.push(b('Scanare optică (de la câțiva metri): camera și blițul caută retroreflexia lentilelor (efectul „ochi de pisică”) și emisia în infraroșu. Imaginea este analizată de un detector clasic și de o rețea neuronală preantrenată, adaptată prin transfer learning.'));
c.push(b('Confirmare magnetică (de aproape): magnetometrul confirmă, la câțiva centimetri, prezența unui aparat electronic activ în zona suspectă.'));
c.push(p('Rezultatele sunt combinate într-un singur nivel de risc, pentru a reduce alarmele false ale fiecărei metode folosite separat. Procesarea se face local, pe telefon: imaginile și rapoartele nu părăsesc dispozitivul.'));
c.push(p('Aplicația este un instrument de verificare preliminară. Ea nu garantează că un spațiu este liber de dispozitive de supraveghere. În special, faptul că nu se găsește nimic în rețea nu înseamnă risc scăzut: o cameră poate înregistra pe card sau poate folosi date mobile.'));
c.push(h2('1.1 Componentele telefonului folosite'));
c.push(p('Ecranul nu este un senzor, pentru că nu măsoară nimic despre mediu, dar este componenta prin care utilizatorul primește instrucțiunile și rezultatul.'));
c.push(table([2000,2900,4738],['Categorie','Componentă','Rol în proiect'],[
 ['Senzor','Camera spate (senzor de imagine)','Retroreflexie, detecția lentilelor, imaginea zonei suspecte'],
 ['Senzor','Radio Wi-Fi','Triajul de rețea'],
 ['Senzor','Magnetometru','Confirmarea de aproape a electronicii active'],
 ['Senzor','Senzor de lumină ambientală','Verifică dacă încăperea este destul de întunecată pentru testul optic'],
 ['Senzor','Giroscop (sau accelerometru)','Avertizează când telefonul se mișcă prea repede la scanarea optică'],
 ['Actuator','Blițul (torch)','Sursă de lumină controlată, care provoacă retroreflexia lentilei'],
 ['Actuator','Vibrația (Vibrator)','Avertizare tactilă când nivelul de risc este ridicat'],
 ['Interfață','Ecranul (afișaj și touch)','Instrucțiuni, indicatori în timp real, rezultat, rapoarte'],
]));
c.push(sp());

c.push(...require('./motivation.js')({h2,p,rich,b,table,sp}));
c.push(...require('./sota.js')({h2,p,rich,b,table,sp}));

// 2
c.push(h1('2. Specificații de proiect'));
c.push(h2('2.1 Specificații funcționale'));
c.push(table([900,5738,3000],['Cod','Cerință','Componentă folosită'],[
 ['F1','Aplicația ghidează utilizatorul pas cu pas: pregătire, triaj de rețea, scanare optică, confirmare magnetică, rezultat.','Ecran'],
 ['F2','Triaj Wi-Fi/LAN: ping pe subrețeaua curentă, apoi verificarea porturilor de cameră (554 și 8554 pentru RTSP, 80, 8080 și 8081 pentru HTTP) pe adresele active și căutarea serviciilor mDNS (_rtsp._tcp, _http._tcp). Rezultatul este indiciul de rețea R.','Radio Wi-Fi'],
 ['F3','Un dispozitiv necunoscut care răspunde pe un port de cameră este marcat suspect și afișat în listă, cu adresa și porturile deschise.','Ecran'],
 ['F4','Se detectează în imaginea de la cameră lentile de cameră, folosind o rețea neuronală preantrenată, adaptată prin transfer learning, și se produce un scor în [0, 1].','Cameră'],
 ['F5','Se detectează punctele de retroreflexie și emisia în infraroșu cu un detector clasic bazat pe luminozitate, pentru a valida rezultatul rețelei.','Cameră, bliț'],
 ['F6','Blițul se aprinde controlat în pasul optic, pentru a provoca retroreflexia lentilei.','Bliț'],
 ['F7','Confirmare magnetică de aproape: calibrare pe fundalul încăperii, filtrare, prag și un scor magnetic în [0, 1].','Magnetometru'],
 ['F8','Nivelul de risc (scăzut, mediu sau ridicat) se obține din câte module fizice semnalează (optic, magnetic) și din indiciul de rețea (vezi 2.3).','Software'],
 ['F9','Rezultatul afișează nivelul de risc, scorurile, imaginea zonei suspecte cu chenar roșu și o recomandare de pași următori.','Ecran'],
 ['F10','Rapoarte (CRUD): raportul se creează din ecranul de rezultat (nume, notă), apare în Istoric, numele și nota se pot modifica, iar raportul se poate șterge, cu confirmare. Stocare locală, în SQLite.','Software'],
 ['F11','Toată procesarea rulează local, fără server. Scanarea de rețea se face doar în rețeaua locală la care este conectat utilizatorul.','Software'],
]));
c.push(sp());
c.push(h2('2.2 Specificații de design'));
c.push(b('Interfață simplă, cu un singur flux principal: pornești scanarea, urmezi instrucțiunile, vezi rezultatul.'));
c.push(b('Indicatorul de risc folosește culori (verde, galben, roșu) însoțite de text, ca să nu depindă doar de culoare.'));
c.push(b('Instrucțiunile apar pe ecran în timpul scanării (de exemplu „mișcă lent telefonul de-a lungul peretelui”).'));
c.push(b('Informare clară înainte de scanare: aplicația este o verificare preliminară, nu o garanție.'));
c.push(b('Fiecare permisiune este explicată înainte de a fi cerută.'));
c.push(h2('2.3 Specificații tehnice'));
c.push(table([2600,7038],['Aspect','Specificație'],[
 ['Platformă','Android, aplicație nativă în Kotlin, interfață în Jetpack Compose. minSdk 24, targetSdk 37.'],
 ['Modul de rețea','Ping și verificarea porturilor în paralel, cu corutine și timeout scurt pe fiecare adresă; descoperirea serviciilor cu NsdManager (mDNS). Indiciul R: nimic sau dispozitiv suspect.'],
 ['Modul magnetometru','Calibrare de 3 secunde pe fundalul încăperii, filtru trece-jos și prag simplu (nivelul de fundal plus o marjă), rafinat dacă rămâne timp. Este un pas de confirmare de aproape, nu o scanare largă.'],
 ['Modul de viziune','CameraX ImageAnalysis pe planul de luminanță (Y), strategia KEEP_ONLY_LATEST, 3–5 cadre pe secundă. Rețea convoluțională ușoară preantrenată (MobileNetV3-small), adaptată prin transfer learning în PyTorch și exportată în TensorFlow Lite cu cuantizare INT8; plus detector clasic bazat pe luminozitate, scris în Kotlin, fără OpenCV.'],
 ['Fuziune','Fiecare modul fizic semnalează când scorul lui depășește pragul; n este numărul modulelor care semnalează. n = 0 și fără indiciu de rețea: risc scăzut. n = 1, sau doar indiciu de rețea: risc mediu. n = 2, sau n = 1 împreună cu un indiciu de rețea: risc ridicat. Indiciul de rețea poate doar să ridice nivelul.'],
 ['Date','Set mic de imagini pozitive și negative, negativele incluzând obiecte asemănătoare (LED-uri, șuruburi, orificii); augmentări simple de iluminare și rotație.'],
 ['Permisiuni','CAMERA, INTERNET, ACCESS_WIFI_STATE, ACCESS_NETWORK_STATE, CHANGE_WIFI_MULTICAST_STATE.'],
 ['Limitări Android','Din Android 10 tabela ARP nu mai poate fi citită, deci dispozitivele se găsesc prin sondare activă. Unele hoteluri izolează clienții și blochează triajul. Camerele fără rețea (doar card SD) sau pe date mobile nu pot fi văzute.'],
 ['Confidențialitate','Procesare locală; rapoartele și imaginile rămân pe dispozitiv.'],
 ['Evaluare','Rata de detecție, rata de alarme false, precizie, recall, timp de scanare, consum de baterie.'],
]));
c.push(sp());
c.push(h2('2.4 Machete (mockups)'));
c.push(p('Machetele de mai jos sunt wireframe-uri de fidelitate scăzută ale celor 10 ecrane principale (ecranul Rețele Wi-Fi de cameră nu are încă o machetă), în ordinea în care apar în aplicație: pregătire, triaj de rețea, scanare optică, confirmare magnetică, rezultat, apoi rapoartele, setările și ghidul. Ele arată structura și elementele fiecărui ecran, nu aspectul final; secțiunea 3 descrie ecranele în detaliu.'));
c.push(...img('fig_macheta1_s.png',600,'Figura 1. Wireframe: Start, Pregătire, Triaj de rețea',false));
c.push(...img('fig_macheta2_s.png',600,'Figura 2. Wireframe: Scanare optică, Scanare magnetică, Rezultat',false));
c.push(...img('fig_macheta3_s.png',600,'Figura 3. Wireframe: Istoric, Detalii raport, Setări, Ghid și Despre',false));

// 3
c.push(h1('3. Descrierea funcționalităților'));
c.push(p('Structura aplicației, pe ecrane și funcționalități:'));
c.push(sec('1. Ecran de start'));
c.push(b('La fiecare pornire, o fereastră de avertizare: aplicația nu garantează 100% că găsește o cameră; se închide cu „Am înțeles”',1));
c.push(b('Buton „Începe scanarea”',1));c.push(b('Acces la Istoric rapoarte, la Setări, la Rețele Wi-Fi de cameră și la Dispozitive Bluetooth',1));
c.push(sec('2. Pregătire'));
c.push(b('Avertisment: aplicația este o verificare preliminară, nu o garanție',1));
c.push(b('Sfaturi: scoate husa cu magneți, stai departe de aparate la calibrare, mișcă telefonul lent',1));
c.push(b('Explicarea permisiunilor; confirmarea „Am citit și am înțeles”',1));
c.push(b('Senzorul de lumină arată nivelul de lumină din încăpere (în lucși), cu un mesaj',1));
c.push(sec('3. Triaj de rețea (radio Wi-Fi + ecran)'));
c.push(b('Scanarea rulează automat, cu bară de progres',1));
c.push(b('Lista dispozitivelor găsite, cu adresă și porturi deschise; marcajul „suspect” pentru porturile de cameră',1));
c.push(sec('4. Scanare optică (cameră + bliț + ecran)'));
c.push(b('Previzualizare video; blițul clipește, iar aplicația compară cadrele cu blițul stins și aprins',1));
c.push(b('Avertizare „mișcați mai lent” de la giroscop; cadrele mișcate sunt ignorate',1));
c.push(b('Mod infraroșu cu camera frontală: într-o încăpere întunecată caută puncte albe sau violet, ca LED-urile infraroșii ale camerelor de noapte',1));
c.push(b('Filtre pentru alarme false: se resping becurile și sclipirile pe fond luminos, chenarele apropiate se unesc, iar un punct trebuie să rămână în același loc ca să fie confirmat',1));
c.push(b('Dacă scanarea optică e prea scurtă (sub 10 cadre analizate), rezultatul se arată ca neconcludent, nu ca risc scăzut',1));
c.push(b('Verificarea unghiului: la un punct suspect, telefonul se înclină 15–25°; dacă punctul dispare, se comportă ca o lentilă',1));
c.push(b('Lista zonelor prioritare (detector de fum, prize, ceasuri, rame, oglinzi...), cu bife salvate în raport',1));
c.push(b('Chenar roșu pe zonele cu lentilă probabilă, punct de retroreflexie sau emisie în infraroșu',1));
c.push(b('Instrucțiuni de unghi și distanță (30–50 cm)',1));
c.push(sec('5. Confirmare magnetică (magnetometru + ecran)'));
c.push(b('Calibrare de 3 secunde, cu telefonul nemișcat',1));
c.push(b('Indicator în timp real al câmpului și al anomaliei',1));
c.push(sec('6. Rezultat'));
c.push(b('Nivel de risc (scăzut / mediu / ridicat) cu scorul fiecărui modul',1));
c.push(b('Imaginea zonei suspecte, cu chenar roșu; recomandare de pași următori',1));
c.push(b('Salvarea raportului, cu nume și notă',1));
c.push(b('Vibrație (actuator) când nivelul de risc este ridicat',1));
c.push(sec('7. Istoric rapoarte'));
c.push(b('Lista rapoartelor salvate, cele mai noi primele, cu data și nivelul de risc',1));
c.push(sec('8. Detalii raport'));
c.push(b('Toate datele raportului, inclusiv imaginea zonei suspecte',1));
c.push(b('Modificarea numelui și a notei; ștergerea raportului, cu confirmare',1));
c.push(sec('9. Setări'));
c.push(b('Comutator pentru vibrație, prag de semnalare reglabil (0,30–0,80) și ștergerea întregului istoric',1));
c.push(sec('10. Ghid și Despre'));
c.push(b('Cum funcționează fiecare metodă, limitările aplicației, ce faceți dacă găsiți un dispozitiv și informații despre proiect',1));
c.push(sec('11. Rețele Wi-Fi de cameră'));
c.push(b('Listează rețelele Wi-Fi din jur cu puterea semnalului; cele cu nume de cameră („IPC-…”, „YI-…”, „Camera-…”) apar primele',1));
c.push(b('Nu intră în nivelul de risc: o rețea cu nume de cameră poate fi a unui vecin. Android limitează scanările la 4 la fiecare 2 minute',1));
c.push(sec('12. Dispozitive Bluetooth'));
c.push(b('Scanează 8 secunde dispozitivele Bluetooth Low Energy din jur, cu puterea semnalului; cele cu nume de cameră apar primele, cele fără nume la final',1));
c.push(b('Nu intră în nivelul de risc: majoritatea camerelor ascunse folosesc Wi-Fi, iar numele Bluetooth pot înșela',1));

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
 ['U5','Utilizator','calibrez telefonul înainte de confirmarea magnetică','rezultatele magnetice să fie corecte'],
 ['U6','Utilizator','văd un nivel de risc simplu (verde, galben, roșu)','să înțeleg rapid rezultatul'],
 ['U7','Utilizator','văd pe imagine zona suspectă încadrată','să știu unde să verific cu atenție'],
 ['U8','Utilizator','știu că imaginile rămân pe telefon și citesc limitările','să îmi păstrez confidențialitatea și să nu mă bazez pe aplicație ca pe o garanție'],
 ['U9','Utilizator avansat','văd scorul fiecărui modul și dispozitivele din rețea','să înțeleg de ce a apărut o avertizare'],
 ['U10','Utilizator avansat','salvez, redenumesc și șterg rapoarte','să compar mai multe încăperi sau locuințe'],
]));
c.push(p('Format: „Ca <tip de utilizator>, pot <obiectiv>, pentru ca <motiv>”.',{spacing:{before:80,after:100}}));
c.push(h2('4.3 Harta căii utilizatorului'));
c.push(table([1500,1600,1600,1650,1650,1638],['','1. Pregătire','2. Triaj rețea','3. Scanare optică','4. Confirmare magnetică','5. Rezultat'],[
 ['Acțiunea utilizatorului','Citește avertismentul, acordă permisiunile','Așteaptă scanarea, citește lista','Filmează zonele cu blițul','Apropie telefonul de zonele suspecte','Citește riscul, salvează raportul'],
 ['Componenta folosită','Ecran','Radio Wi-Fi, ecran','Cameră, bliț, ecran','Magnetometru, ecran','Ecran'],
 ['User stories','U1, U3, U8','U4, U9','U2, U7','U2, U5','U6, U7, U8, U10'],
]));
c.push(h2('4.4 User story detaliat: scanarea unei camere de cazare'));
c.push(rich([{text:'Povestea (U1 + U4 + U6 + U7). ',bold:true},'Ca turist care a închiriat un apartament, pot scana camera cu telefonul meu și primesc un nivel de risc clar, pentru ca să știu dacă trebuie să verific mai atent anumite obiecte înainte să mă instalez.']));
c.push(table([2300,7338],['Element','Descriere'],[
 ['Actor','Utilizator (turist / chiriaș)'],
 ['Precondiții','Aplicația este instalată; telefonul este conectat la rețeaua Wi-Fi a locuinței; telefonul are cameră, bliț și magnetometru.'],
 ['Declanșator','Utilizatorul apasă „Începe scanarea”.'],
 ['Rezultat','Utilizatorul vede nivelul de risc și zonele suspecte, iar raportul poate fi salvat local.'],
]));
c.push(sp());
c.push(sec('Scenariul principal'));
c.push(b('Utilizatorul apasă „Începe scanarea”; ecranul afișează avertismentul, sfaturile și explicația permisiunilor.'));
c.push(b('Utilizatorul acordă permisiunile; aplicația pornește triajul de rețea și afișează dispozitivele găsite.'));
c.push(b('Aplicația trece la scanarea optică: aprinde blițul, iar utilizatorul filmează obiectele suspecte (detector de fum, priză, oglindă, ceas).'));
c.push(b('Modulul de viziune caută lentile, retroreflexie și emisie în infraroșu și încadrează cu roșu zonele probabile.'));
c.push(b('Utilizatorul apropie telefonul de zonele suspecte; după calibrare, magnetometrul confirmă sau nu un aparat activ.'));
c.push(b('Aplicația combină modulele fizice cu indiciul de rețea și afișează nivelul de risc și imaginea zonei suspecte.'));
c.push(b('Utilizatorul salvează raportul, cu un nume și o notă; raportul rămâne pe telefon.'));
c.push(sec('Scenarii alternative'));
c.push(b('Permisiunile pentru rețea sunt refuzate sau rețeaua izolează clienții: triajul se marchează „incomplet”, iar scanarea continuă cu modulele fizice. Nivelul nu este coborât din acest motiv.'));
c.push(b('Calibrarea eșuează (câmp magnetic instabil): ecranul cere utilizatorului să se îndepărteze de aparate și să repete calibrarea.'));
c.push(b('Iluminare insuficientă sau obiect prea departe: scanarea optică afișează o instrucțiune de corectare (unghi, distanță).'));
c.push(b('Nicio anomalie: se afișează risc scăzut, cu mențiunea că rezultatul nu garantează absența dispozitivelor.'));
c.push(b('Utilizatorul oprește scanarea înainte de final: rezultatele parțiale nu se salvează ca raport complet.'));
c.push(sec('Criterii de acceptare'));
c.push(table([1000,2900,2900,2838],['Cod','Dat fiind…','Când…','Atunci…'],[
 ['A1','permisiunile pentru rețea sunt acordate','se termină triajul','se afișează dispozitivele găsite și indiciul de rețea'],
 ['A2','triajul nu poate rula (permisiune refuzată, rețea izolată)','se calculează rezultatul','triajul apare ca incomplet și nivelul nu este coborât'],
 ['A3','scanarea optică este pornită','telefonul vede o lentilă iluminată de bliț','zona este încadrată cu roșu'],
 ['A4','calibrarea s-a încheiat cu succes','telefonul se apropie de un aparat activ','apare anomalia, peste prag'],
 ['A5','niciun modul fizic nu semnalează și nu există indiciu de rețea','se calculează rezultatul','nivelul este scăzut, cu mențiunea de limitare'],
 ['A6','un singur modul fizic semnalează, sau există doar indiciu de rețea','se calculează rezultatul','nivelul este mediu (avertizare)'],
 ['A7','ambele module fizice semnalează, sau unul semnalează și există indiciu de rețea','se calculează rezultatul','nivelul este ridicat'],
 ['A8','scanarea s-a încheiat','utilizatorul salvează, redenumește sau șterge raportul','modificarea apare în Istoric'],
]));
c.push(h2('4.5 Diagrame'));
c.push(p('Cerințele sunt descrise prin cinci diagrame, alese ca să acopere toate cele trei categorii: comportament („cum”) prin use-case, sequence și activity, structură („ce”) prin class și funcțiile de prelucrare a datelor prin data-flow.'));
c.push(h2('Diagrama use-case'));
c.push(p('Arată funcționalitățile văzute din perspectiva actorilor. Cazurile principale (verde) sunt cele pe care testele trebuie să le acopere în primul rând; cele secundare (galben) completează aplicația. Pornirea scanării include triajul de rețea, scanarea optică și confirmarea magnetică. Editarea și ștergerea extind consultarea istoricului. Utilizatorul avansat moștenește toate cazurile utilizatorului.'));
c.push(...img('fig_usecase_s.png',470,'Figura 4. Diagrama use-case'));
c.push(h2('Diagrama de secvență'));
c.push(p('Arată, în ordine cronologică, interacțiunea dintre utilizator, ecran și module în scenariul principal.'));
c.push(...img('fig_secventa_s.png',500,'Figura 5. Diagrama de secvență a scanării'));
c.push(h2('Diagrama de activitate'));
c.push(p('Arată fluxul scanării și modul în care se obține nivelul de risc din numărul modulelor fizice care semnalează (n) și din indiciul de rețea (R).'));
c.push(...img('fig_activitate_s.png',440,'Figura 6. Diagrama de activitate a scanării'));
c.push(h2('Diagrama de clase'));
c.push(p('Arată structura aplicației: clasele, atributele și operațiile lor, precum și relațiile dintre ele. Cele trei module de detecție (rețea, magnetometru, viziune) implementează aceeași interfață. Repozitoriul de rapoarte oferă cele patru operații CRUD peste baza de date SQLite.'));
c.push(...img('fig_clase_s.png',470,'Figura 7. Diagrama de clase'));
c.push(h2('Diagrama de flux de date'));
c.push(p('Arată cum circulă datele între senzori, procese și stocare (diagrama de nivel 1). Triajul de rețea (0.0) trimite sonde în rețeaua locală, iar indiciul rezultat ajunge la fuziune. Datele salvate rămân doar în stocarea locală D1.'));
c.push(...img('fig_dfd_s.png',600,'Figura 8. Diagrama de flux de date'));

// 5
c.push(h1('5. Tech stack'));
c.push(p('Stack-ul de mai jos este derivat din cerințele funcționale (secțiunea 2.1).'));
c.push(h2('5.1 De la funcții la cerințe de dezvoltare'));
c.push(table([2300,3700,3638],['Funcție','Cerință de dezvoltare','Instrument'],[
 ['Triaj de rețea (F2, F3)','Ping și porturi pe zeci de adrese în paralel, descoperire de servicii','Corutine Kotlin, java.net (InetAddress, Socket), NsdManager'],
 ['Previzualizare și captură (F4, F5, F9)','Flux video în timp real, acces la planul Y al cadrelor','CameraX (Preview, ImageAnalysis)'],
 ['Controlul blițului (F6)','Bliț în regim continuu','CameraX (enableTorch)'],
 ['Avertizare prin vibrație (F8)','Vibrație cu pattern la nivel de risc ridicat','Vibrator, VibrationEffect (permisiunea VIBRATE)'],
 ['Recunoașterea lentilelor (F4)','Adaptarea unui model preantrenat (transfer learning) și inferență pe telefon','PyTorch pentru antrenare; TensorFlow Lite INT8 pe telefon'],
 ['Retroreflexie și infraroșu (F5)','Analiză de luminozitate pe cadre, detecția punctelor intense','Cod propriu în Kotlin'],
 ['Câmpul magnetic (F7)','Citire pe 3 axe la zeci de Hz, calibrare, filtru, prag','SensorManager (câmp magnetic), cod propriu în Kotlin'],
 ['Fuziunea (F8)','Praguri pe module și regula nivelului cu indiciul de rețea','Cod propriu în Kotlin'],
 ['Interfața (F1, F9)','Ecrane, navigare, instrucțiuni și chenare pe imagine','Jetpack Compose, Material 3'],
 ['Rapoarte (F10)','Creare, listare, editare și ștergere locale, cu imaginea zonei suspecte','SQLite (SQLiteOpenHelper)'],
 ['Evaluarea modelului','Calcul de precizie, recall, rată de alarme false','Python: scikit-learn, Matplotlib'],
 ['Testare','Teste pentru logica de procesare, fuziune și validare','JUnit, kotlinx-coroutines-test; teste pe un telefon Android real'],
]));
c.push(sp());
c.push(h2('5.2 Rezumatul stack-ului'));
c.push(table([2300,7338],['Domeniu','Tehnologii și rolul lor'],[
 ['Aplicația mobilă','Kotlin și Android Studio. Jetpack Compose pentru interfață, CameraX pentru cameră și bliț, SensorManager pentru magnetometru, java.net și NsdManager pentru triaj, SQLite pentru rapoarte, Gradle pentru build.'],
 ['Învățare automată','Python, PyTorch (adaptarea unui model preantrenat), export în TensorFlow Lite cu cuantizare INT8, torchvision (augmentări), scikit-learn pentru metrici.'],
 ['Backend','Niciunul. Procesarea este locală, fără server și fără transmiterea imaginilor, conform F11.'],
 ['Alte instrumente','Git și GitHub (repozitoriul AntiCreep) pentru versionare; JUnit pentru teste; un telefon Android real pentru verificare.'],
]));
c.push(sp());
c.push(p('Observație: valorile magnetometrului și ale camerei diferă între telefoane, de aceea calibrarea și pragurile fac parte din aplicație, nu din configurarea unui telefon anume.'));

const doc=new Document({
 styles:{default:{document:{run:{font:'Calibri',size:22}}},
  paragraphStyles:[
   {id:'Heading1',name:'Heading 1',basedOn:'Normal',next:'Normal',quickFormat:true,run:{size:30,bold:true,color:'1F3864'},paragraph:{spacing:{before:280,after:120},outlineLevel:0}},
   {id:'Heading2',name:'Heading 2',basedOn:'Normal',next:'Normal',quickFormat:true,run:{size:25,bold:true,color:'2F5496'},paragraph:{spacing:{before:180,after:80},outlineLevel:1}}]},
 numbering:{config:[{reference:'bul',levels:[
  {level:0,format:LevelFormat.BULLET,text:'•',alignment:AlignmentType.LEFT,style:{paragraph:{indent:{left:540,hanging:270}}}},
  {level:1,format:LevelFormat.BULLET,text:'–',alignment:AlignmentType.LEFT,style:{paragraph:{indent:{left:1080,hanging:270}}}}]}]},
 sections:[{properties:{page:{size:{width:11906,height:16838},margin:{top:1134,bottom:1134,left:1134,right:1134}}},children:c}]});
Packer.toBuffer(doc).then(buf=>fs.writeFileSync('Detectorul-de-Creeps-Documentatie-Simplificat.docx',buf));
