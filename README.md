# AntiCreep (Detectorul de Creeps)

Aplicație Android care ajută pe cineva aflat într-un spațiu de cazare (apartament închiriat, cameră de hotel) să verifice rapid dacă există indicii ale unei **camere ascunse**. Folosește doar senzorii telefonului, fără echipament special.

Proiect pentru SMA/CHS, de Popa Tijana și Păun David.

> **Important:** aplicația este o verificare preliminară, nu o garanție. Un rezultat „risc scăzut" nu înseamnă că nu există o cameră. Vezi „Cât de bine detectează".

## De ce

Camerele miniaturale pot fi ascunse în obiecte obișnuite: detectoare de fum, ceasuri, încărcătoare USB sau decorațiuni [6], [7]. Airbnb a interzis din 30 aprilie 2024 camerele de securitate din interiorul locuințelor din anunțuri [1], iar în România filmarea unei persoane într-o locuință fără drept este infracțiunea de violare a vieții private [2]. Regulile nu ajută însă un oaspete care vrea să afle, în seara sosirii, dacă încăperea are o cameră.

Omul singur le găsește greu: în studiul LAPD (379 de participanți), căutarea cu ochiul liber a găsit 46,0% din camere [4]. Metodele existente au limite: scanarea rețelei vede doar camerele din aceeași rețea [6], [7], analiza traficului Wi-Fi vede doar camerele care transmit în direct [3], [8], iar LAPD cere un senzor time-of-flight rar pe telefoane [5]. Autorii SCamF recomandă combinarea metodelor [3]. AntiCreep face asta pe un telefon obișnuit: combină mai multe verificări într-un singur nivel de risc și explică rezultatul (ce modul a semnalat, unde, ce mai e de verificat). Totul rulează local.

## Cum funcționează

Scanarea are trei pași, de la larg la îngust:

| Pas | Ce face | Ce folosește |
|---|---|---|
| 1. Triaj de rețea | Caută în Wi-Fi dispozitive care se comportă ca o cameră | Radio Wi-Fi |
| 2. Scanare optică | Caută reflexia lentilei: puncte mici, rotunde și foarte luminoase, comparând cadre cu blițul stins și aprins | Cameră, bliț, giroscop |
| 3. Confirmare magnetică | Măsoară dacă lângă un obiect apare un câmp magnetic anormal | Magnetometru |

Rezultatele se combină într-un nivel de risc:
- Un modul fizic (optic, magnetic) „semnalează" când scorul lui trece de prag (implicit 0,50, reglabil în Setări între 0,30 și 0,80). n = numărul modulelor care semnalează.
- n = 0: **scăzut**. n = 1: **mediu**. n = 2: **ridicat**.
- Indiciul de rețea poate doar să ridice nivelul (doar el: mediu; n = 1 plus rețea: ridicat). Un triaj incomplet nu coboară niciodată nivelul.
- Un „risc scăzut" fără scanare optică sau magnetică completă apare ca **neconcludent**.

## Ce face aplicația

**Fluxul:** Start → Pregătire → Triaj de rețea → Scanare optică → Confirmare magnetică → Rezultat. De pe Start se ajunge și la Rețele Wi-Fi de cameră, Istoric, Setări și Ghid.

- **Triaj de rețea:** ping și porturi (554, 8554, 80, 8080, 8081) pe subrețea, servicii mDNS, SSDP/UPnP și ONVIF. Citește antetul și titlul paginii web, ca să deosebească o cameră de o imprimantă. Un port web singur nu face un dispozitiv suspect; routerul nu e niciodată suspect.
- **Rețele Wi-Fi de cameră:** listează rețelele din jur cu puterea semnalului. Numele de tip `IPC-…`, `YI-…`, `Camera-…` apar primele.
- **Scanare optică:** trei moduri: diferență între cadre cu bliț (implicit), un singur cadru și infraroșu cu camera frontală. În modul diferență, expunerea se adaptează o singură dată, cu blițul aprins, apoi se blochează (expunerea automată și balansul de alb). Astfel, cadrele cu blițul stins și aprins au aceeași expunere și se pot compara. Fără blocare, pe întuneric, telefonul se readapta la fiecare comutare a blițului, iar cadrele aprinse ieșeau albe. Adaptarea durează 0,5–2,5 s la pornire, la **Resetează**, la schimbarea modului și la revenirea în aplicație; cadrele din acest timp nu se analizează. Alarmele false se reduc prin: respingerea surselor de lumină (luminoase și fără bliț), verificarea contrastului local, unirea punctelor apropiate și confirmarea punctelor care rămân în același loc în mai multe cadre. Giroscopul oprește analiza când telefonul se mișcă prea repede. Utilizatorul poate verifica unghiul (o lentilă dispare la înclinare, un LED nu) și bifa 8 zone prioritare.
- **Confirmare magnetică:** calibrare de 3 secunde pe fundal, scor în [0, 1], indicator în timp real.
- **Rezultat:** nivelul de risc cu culoare, scorurile, imaginea cu chenar roșu, dispozitivele suspecte, zonele verificate și neverificate. La risc ridicat telefonul vibrează (opțional).
- **Rapoarte:** salvare, listare, editare și ștergere, în SQLite local.
- **Setări:** aspect (automat, luminos, întunecat), limbă (automat, română, engleză, spaniolă, germană), vibrație, prag, ștergerea istoricului.
- **Mod demonstrație:** apăsare lungă pe titlul din Start. Rapoartele create așa sunt marcate DEMO.

**Teste:** peste 150 de teste unit (inclusiv teste pe socket-uri reale pentru triaj) și 8 teste instrumentate pentru baza de date, care se rulează pe telefon sau emulator. Testat pe un singur telefon Android, unde senzorii funcționează.

## Cât de bine detectează

Aplicația rulează cap-coadă, dar **acuratețea nu a fost măsurată** și nu susținem că depășește alte metode.

- **Rețea (cel mai promițător):** majoritatea camerelor ascunse din cazări sunt IP, pe Wi-Fi. Nu vede camere care înregistrează pe card sau folosesc date mobile, iar unele hoteluri izolează clienții.
- **Optic:** filtrele reduc alarmele false, dar nu există o verificare reală că un punct este lentilă. Șuruburile, cromul și ceramica lucioasă pot trece. Lentilele sub 3–4 mm sunt probabil prea mici la 640×480 (estimare din cod, neverificată).
- **Expunerea blocată (modul diferență):** rămâne aceeași cât timp telefonul se mișcă. Dacă a fost reglată pe o scenă îndepărtată, un obiect apropiat iese supraexpus și reflexia unei lentile se poate pierde în alb; invers, imaginea iese mai întunecată. Aproape de obiecte, adaptarea durează mai mult, pentru că blițul le luminează mult mai puternic. Deocamdată, după ce vă apropiați de un obiect, apăsați **Resetează**. Unele telefoane pot ignora blocarea: în Logcat (eticheta `OpticScan`), timpul de expunere și ISO trebuie să rămână aceleași cu blițul stins și aprins.
- **Magnetic:** reacționează la orice metal sau curent, nu doar la o cameră. Câmpul unei camere mici e adesea mai slab. Nu știe unde a văzut optica o zonă suspectă.
- Pragurile au fost încercate doar pe un telefon, iar triajul de rețea nu are încă o verificare documentată într-o rețea reală.

## Ce mai trebuie îmbunătățit

1. **Evaluare reală:** set de imagini pozitive și negative, rată de detecție și de alarme false, timp, consum de baterie, pe mai multe telefoane.
2. **Detectorul optic:** un scor care măsoară cât seamănă punctul cu o lentilă (contrast, stabilitate, dispariție la înclinare), cu verificarea unghiului inclusă în scor. Planul prevede o rețea neuronală mică (MobileNetV3-small, TensorFlow Lite) pe zona din jurul punctului; lipsesc datele, antrenarea și modelul. Expunerea ar trebui reajustată automat când cadrele cu bliț ies aproape albe sau foarte întunecate ori după o mișcare mare, nu doar la **Resetează**.
3. **Magnetometru:** calibrare în zona suspectă, legat de zonele marcate de optică, minim de secunde peste prag.
4. **Rețea:** recunoașterea producătorului după MAC (din Android 10 tabela ARP nu mai e accesibilă, deci e nevoie de altă sursă) și rețele mai mari de /24.
5. **Android 17:** cererea și refuzul permisiunii „rețea locală" nu au fost încercate pe un telefon cu această versiune.

## Rularea proiectului

Cerințe: Android Studio (sau SDK Android 37 și JDK 17+) și un telefon Android 7.0 (API 24) sau mai nou, cu cameră, bliț și magnetometru. Giroscopul e recomandat, dar nu obligatoriu.

```bash
sh ./gradlew :app:assembleDebug             # construiește aplicația
sh ./gradlew :app:testDebugUnitTest         # teste unit, pe calculator
sh ./gradlew :app:connectedDebugAndroidTest # teste pe telefon/emulator conectat
```

`gradlew` nu are drept de execuție în depozit, de aceea comenzile folosesc `sh`. `local.properties` nu e în depozit: Android Studio îl creează, iar în linia de comandă calea către SDK se dă prin `ANDROID_HOME` sau `sdk.dir=...`.

## Structura codului

Totul e în `app/src/main/java/com/example/detectorulcreeps/`. Textele sunt în `res/values*/strings.xml`, în patru limbi (implicit engleză).

| Fișiere | Rol |
|---|---|
| `MainActivity.kt`, `Theme.kt`, `AppLanguage.kt`, `AppSettings.kt`, `SettingsScreen.kt` | Navigare, temă și limbă, setări |
| `PreparationScreen.kt`, `LightSensorReader.kt`, `Disclaimer.kt`, `GuideScreen.kt` | Pregătire, avertizări, ghid |
| `NetworkTriage.kt`, `NetworkScanner.kt`, `MulticastDiscovery.kt`, `CameraSignals.kt`, `NetworkTriageScreen.kt` | Triajul de rețea |
| `SsidScan.kt`, `WifiNetworkScanner.kt`, `WifiScanScreen.kt` | Rețele Wi-Fi de cameră |
| `RetroreflectionDetector.kt`, `BlobFilters.kt`, `InfraredDetector.kt`, `OpticScanScreen.kt`, `Snapshot.kt` | Scanarea optică |
| `MotionReader.kt`, `ZoneChecks.kt` | Giroscop, verificarea unghiului, zone prioritare |
| `MagnetometerReader.kt`, `MagnetometerProcessor.kt` | Scanarea magnetică |
| `Fusion.kt`, `ResultScreen.kt`, `Vibration.kt` | Nivelul de risc și rezultatul |
| `Report.kt`, `ReportDatabase.kt`, `ReportScreens.kt` | Rapoarte salvate |

## Permisiuni

| Permisiune | La ce folosește |
|---|---|
| `CAMERA` | Scanarea optică |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` | Triajul de rețea (inclusiv mDNS și SSDP) |
| `ACCESS_LOCAL_NETWORK` | Rețeaua locală (cerută de Android 17 sau mai nou) |
| `CHANGE_WIFI_STATE`, `NEARBY_WIFI_DEVICES` (Android 13+) sau `ACCESS_FINE_LOCATION` (până la Android 12) | Scanarea rețelelor Wi-Fi din jur |
| `VIBRATE` | Vibrația la risc ridicat |

Magnetometrul, giroscopul și senzorul de lumină nu cer permisiuni.

## Confidențialitate

Procesarea e locală, fără server. Imaginile și rapoartele rămân pe telefon, iar scanarea de rețea se face doar în rețeaua la care e conectat utilizatorul. Dacă găsiți un dispozitiv suspect, nu îl atingeți: fotografiați-l și anunțați gazda, platforma sau autoritățile.

## Documentație și licență

Documentele proiectului sunt în depozit: `Detectorul-de-Creeps-Documentatie.docx`, varianta simplificată `Detectorul-de-Creeps-Documentatie-Simplificat.docx`, `AntiCreep_Documentatie_Partea1.docx` și prezentarea `Detectorul-de-Creeps-Prezentare.pptx`. Licența este în fișierul `LICENSE`.

## Surse

Numerele corespund bibliografiei din documentația proiectului (Partea I).

1. Politica Airbnb privind camerele de securitate din locuințe (în vigoare din 30 aprilie 2024).
2. Codul penal român: violarea vieții private.
3. SCamF, detectarea camerelor wireless prin analiza traficului Wi-Fi criptat (ACSAC 2022).
4. LAPD, Laser-Assisted Photography Detection (ACM SenSys 2021), lucrarea autorilor.
5. Articol despre lucrarea LAPD.
6. Articol SANS despre găsirea camerelor ascunse cu nmap.
7. Pagina Fing despre găsirea camerelor ascunse (sursă a producătorului aplicației).
8. Wu și Lagesse, detectarea camerelor prin corelarea traficului wireless cu mișcarea din video.
