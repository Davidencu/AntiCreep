// Secțiunea „Stadiul actual (state of the art)”, comună celor două variante ale documentației.
// Faptele vin din cele patru pagini citite pe 24.11.2026 (vezi lista de surse de la finalul secțiunii).
const { Paragraph, TextRun, ExternalHyperlink } = require('docx');

const SOURCES = [
  {
    id: '[1]',
    text: 'LAPD: Hidden Spy Camera Detection using Smartphone Time-of-Flight Sensors, ACM SenSys 2021. ',
    note: 'Pagina proiectului, KAIST CyPhy Lab: ',
    url: 'https://www.cyphy.kaist.ac.kr/research/lapd',
  },
  {
    id: '[2]',
    text: 'Zeljka Zorz, „How to find hidden spy cameras with a smartphone”, Help Net Security, 23.11.2021: ',
    url: 'https://www.helpnetsecurity.com/2021/11/23/find-hidden-cameras-smartphone/',
  },
  {
    id: '[3]',
    text: 'Johannes Ullrich, „How to Find Hidden Cameras in your AirBNB”, SANS Internet Storm Center, 11.04.2019: ',
    url: 'https://isc.sans.edu/diary/24834',
  },
  {
    id: '[4]',
    text: 'Fing Team, „How to Find Hidden Cameras in an Airbnb or Hotel”, 05.05.2026 (pagină a producătorului aplicației Fing, deci nu este o sursă neutră): ',
    url: 'https://www.fing.com/news/how-to-find-hidden-cameras-in-your-airbnb/',
  },
];

module.exports = function sota({ h2, p, rich, b, table, sp }) {
  const out = [];
  out.push(h2('1.3 Stadiul actual (state of the art)'));
  out.push(p(
    'Înainte să construim aplicația, am citit ce s-a făcut deja pentru găsirea camerelor ascunse. Metodele se împart în câteva categorii, iar fiecare are limite clare. ' +
    'Cele de mai jos sunt cele descrise în sursele citite la finalul secțiunii; nu este o trecere în revistă completă a pieței. AntiCreep pornește de la ele și le continuă, așa cum arată poziționarea de la final.'));
  out.push(table([1900, 2700, 3700, 1338], ['Metodă', 'Ce găsește', 'Limite', 'Sursa'], [
    ['Inspecție vizuală și lanternă',
     'Obiecte suspecte (detectoare de fum, încărcătoare, ceasuri); lentila strălucește la unghiuri diferite într-o cameră întunecată',
     'Depinde de atenția omului. În studiul autorilor LAPD, cu ochiul liber s-a găsit 46,0% din camere',
     '[1], [3], [4]'],
    ['Scanare de rețea (Fing, nmap)',
     'Camere IP conectate la rețeaua scanată: lista dispozitivelor, producătorul, porturi deschise (SANS propune 80, 8000, 8080, 443 și altele)',
     'Doar camerele din aceeași rețea. Hotelurile izolează adesea clienții. O cameră în alt VLAN, protejată de firewall sau care înregistrează local nu apare',
     '[3], [4]'],
    ['Detector RF',
     'Camere care emit radio, chiar pe altă rețea',
     'Cere un aparat separat. Dă alarme false de la routere și boxe Bluetooth. Autorul SANS spune că nu știe cât de bine funcționează',
     '[3], [4]'],
    ['Detector optic dedicat (lens finder)',
     'Lentile, prin reflexia unor LED-uri roșii, cu sau fără rețea',
     'Cere cameră întunecată și răbdare; lentilele foarte mici pot fi ratate',
     '[4]'],
    ['Camera frontală a telefonului, pentru infraroșu',
     'LED-urile infraroșii ale camerelor de noapte, ca puncte mici albe sau violet',
     'Doar camerele cu LED-uri IR. Funcționează dacă camera frontală nu are filtru IR, ceea ce sursa spune că e de obicei cazul',
     '[4]'],
    ['Cercetare: LAPD (senzor time-of-flight)',
     'Reflexia lentilei (retroreflexie), inclusiv la camere fără semnal radio. În studiul autorilor, cu 379 de participanți: 88,9% detecție',
     'Cere un telefon cu senzor ToF. Reflexia se vede doar într-o zonă îngustă (±10°). Aproximativ un minut pe obiect. Rezoluția mică dă alarme false, filtrate cu ML',
     '[1], [2]'],
  ]));
  out.push(sp());
  out.push(p(
    'Cifrele de detecție ale LAPD sunt cele din rezumatul autorilor; pagina proiectului nu spune cum este definită rata, ' +
    'câte camere s-au folosit sau care este rata de alarme false.'));

  out.push(rich([{ text: 'De unde pornim. ', bold: true },
    'Niciuna dintre metode nu acoperă toate cazurile. AntiCreep combină, pe un telefon obișnuit și fără aparate suplimentare, ' +
    'metodele care se pot face cu telefonul, într-un singur nivel de risc:']));
  out.push(b('Rețea: ca la Fing și nmap, se caută porturi de cameră (554, 8554, 80, 8080, 8081) și servicii mDNS; un port web singur nu ajunge, se caută și semne de cameră în răspunsul serverului. ' +
    'Rezultatul este doar un indiciu, pentru că limitele sunt aceleași: aceeași rețea, izolarea clienților în hoteluri, camere offline.'));
  out.push(b('Optic: același principiu fizic ca LAPD și detectoarele optice (retroreflexia lentilei), dar cu blițul și camera obișnuită, ' +
    'fără senzor ToF. Autorii LAPD propun blițul și camera RGB ca îmbunătățire a metodei lor [2]. ' +
    'Diferența dintre cadre cu blițul stins și aprins elimină sursele de lumină constante.'));
  out.push(b('Verificarea unghiului: reflexia unei lentile se vede doar într-o zonă îngustă [1], deci un punct care dispare la ' +
    'o înclinare de 15–25° se comportă ca o lentilă, iar unul care rămâne seamănă cu un LED. Pragurile sunt alese din această idee ' +
    'și nu au fost încă ajustate pe o lentilă reală.'));
  out.push(b('Infraroșu: descris în [4]; în AntiCreep este un mod al scanării optice, cu camera frontală, care caută puncte mici, foarte luminoase, albe sau violet, într-o încăpere întunecată. Merge doar dacă telefonul nu are filtru IR la camera frontală.'));
  out.push(b('Confirmarea magnetică este alegerea noastră pentru verificarea de aproape. Sursele citite nu o evaluează, ' +
    'deci eficiența ei trebuie măsurată de noi.'));
  out.push(p(
    'Nu am măsurat încă acuratețea AntiCreep, așa că nu susținem că depășește LAPD sau alte metode. ' +
    'Contribuția proiectului este combinarea metodelor pe un telefon obișnuit, cu un rezultat explicat utilizatorului și raport salvat local.'));

  out.push(rich([{ text: 'Surse (pagini citite la 24.11.2026)', bold: true }], { spacing: { before: 120, after: 60 } }));
  for (const s of SOURCES) {
    const kids = [new TextRun({ text: `${s.id} ${s.text}`, size: 20 })];
    if (s.note) kids.push(new TextRun({ text: s.note, size: 20 }));
    kids.push(new ExternalHyperlink({
      link: s.url,
      children: [new TextRun({ text: s.url, size: 20, color: '1F4E9E', underline: {} })],
    }));
    out.push(new Paragraph({ spacing: { after: 60 }, children: kids }));
  }
  return out;
};
