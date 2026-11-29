// Secțiunea „Motivație”, comună celor două variante ale documentației.
// Faptele despre camere și metode vin din sursele [1]–[4] listate la secțiunea „Stadiul actual”.
module.exports = function motivation({ h2, p, rich, b, table, sp }) {
  const out = [];
  out.push(h2('1.2 Motivație'));
  out.push(p(
    'Un spațiu de cazare închiriat este un loc în care oamenii se simt în siguranță, dar nu pot controla ce se află în el. ' +
    'Aplicația pornește de la patru observații.'));

  out.push(rich([{ text: '1. Camerele pot fi ascunse în obiecte obișnuite și sunt ieftine. ', bold: true },
    'Sursele indică locuri ca detectoare de fum, ceasuri digitale, încărcătoare USB, purificatoare de aer sau decorațiuni de perete [3], [4]. ' +
    'Autorul SANS descrie drept situație tipică un proprietar fără cunoștințe avansate, care folosește camere ieftine, de raft, conectate la rețeaua locală [3].']));
  out.push(rich([{ text: '2. Omul le găsește greu fără ajutor. ', bold: true },
    'În studiul autorilor LAPD, cu 379 de participanți, căutarea cu ochiul liber a găsit doar 46,0% din camere [1]. ' +
    'Cifra este cea din rezumatul lor, dar arată că o simplă privire prin cameră nu este de ajuns.']));
  out.push(rich([{ text: '3. Metodele bune cer aparate speciale sau acoperă doar o parte din cazuri. ', bold: true },
    'Detectoarele RF și cele optice dedicate sunt aparate separate [3], [4]. Metoda cercetată în LAPD cere un telefon cu senzor time-of-flight, ' +
    'care nu este răspândit, și durează aproximativ un minut pe obiect [2]. Scanarea de rețea este gratuită sau ieftină și nu cere hardware suplimentar [4], ' +
    'dar vede doar camerele din aceeași rețea și poate fi blocată în hoteluri [3], [4].']));
  out.push(rich([{ text: '4. Utilizatorul are deja un telefon cu mai mulți senzori. ', bold: true },
    'Camera, blițul, magnetometrul, giroscopul și radioul Wi-Fi sunt într-un telefon obișnuit. ' +
    'Ele nu înlocuiesc un aparat profesional, dar pot da o primă verificare rapidă, fără cheltuială.']));

  out.push(rich([{ text: 'Ce urmărește proiectul. ', bold: true },
    'Un instrument de verificare preliminară, pe care îl poate folosi oricine, cu un telefon obișnuit, care:']));
  out.push(b('combină mai multe metode într-un singur nivel de risc, ca limitele uneia să fie acoperite parțial de celelalte;'));
  out.push(b('explică rezultatul (ce modul a semnalat și de ce), ca utilizatorul să știe ce să verifice mai departe;'));
  out.push(b('păstrează totul pe telefon: imaginile și rapoartele nu părăsesc dispozitivul;'));
  out.push(b('spune deschis ce nu poate face: un rezultat „risc scăzut” nu garantează că nu există o cameră.'));
  out.push(p(
    'Aplicația nu înlocuiește inspecția fizică și nu are rol juridic. Dacă găsiți un dispozitiv suspect, nu îl atingeți: ' +
    'fotografiați-l și anunțați gazda sau autoritățile.'));
  out.push(p('Sursele [1]–[4] sunt listate la finalul secțiunii 1.3.'));
  return out;
};
