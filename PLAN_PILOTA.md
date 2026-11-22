# Radni nalog · Android, Kotlin i Jetpack Compose

Radi u `C:\AndroidProjects\Fan_Monitor_Full`. Cilj je da vlasnik na telefonu vidi oba uređaja, postavi osobna upozorenja, upari pločicu i podijeli pristup. Redoslijed čitanja i prvi korak nakon prompta opisani su u [lokalnom AGENTS.md](AGENTS.md). Za međuovisnosti koristi [glavni plan](<C:/Users/ivek8/Documents/ChatGPT/AndroidSensorApp/pilot/README.md>), a za emulatore i pilot-projekt [vodič za Firebase](<C:/Users/ivek8/Documents/ChatGPT/AndroidSensorApp/pilot-backend/FIREBASE-I-OKOLINA.md>). Specifikaciju poruka i API-ja preuzmi iz zajedničke sheme i B0 primjera. Za rad na korisničkom sučelju dovoljni su primjeri i emulatori.

## Što već postoji

Stanje prema lokalnom kodu i rezultatima razgovora, 21. 11. 2026. Plan A0–A6 ispod i dalje opisuje cilj i kriterije predaje; djelomična implementacija nije završetak faze.

| Područje | Aktualno stanje |
|---|---|
| Varijante i prijava | `localDebug` koristi Auth i RTDB emulatore; `pilotDebug` i `pilotRelease` koriste pilot Firebase konfiguraciju. Login i odjava postoje, ali potvrda adrese i dokaz izolacije korisnika ostaju otvoreni. |
| Uređaji i senzori | Aplikacija čita `devices` i registrirane senzore. Na kartici prikazuje njihov naziv i zadnje očitanje iz `readings` te nudi promjenu naziva. `latestReadings` nije potreban za trenutačni prikaz. Gumb za dodavanje uređaja još nema funkciju. |
| Povijest | Detalji prikazuju sva valjana mjerenja za odabranih 1 h, 24 h, 7 ili 30 dana, uz zumiranje i odabir točke. Firebase upit i vremenska os koriste iste granice po polju `timestamp`, izračunate pri otvaranju ili odabiru raspona. Nema straničenja ni lokalne baze povijesti. |
| Prijelazna shema | Android više ne čita `voltageReadings`. Stari podaci nisu izbrisani niti migrirani. Novi `timestamp` tumači se kao vrijeme mjerenja u milisekundama; nevaljana očitanja se odbacuju. |
| Arhitektura | Modeli su u `model/`, Firebase pristup senzorima u `data/SensorRepository.kt`, a stanje početnog zaslona i detalja u ViewModelima. Kartica i Preview su u `screens/home/SensorCard.kt`. Pojedinosti su u [strukturi koda](STRUKTURA_KODA.md). |
| Gradle | Bazni paket je `com.example.fanmonitor`, minSdk 26, compileSdk 35, targetSdk 34. Trenutačna `release` konfiguracija koristi **debug potpis**; to nije zaseban ključ za distribuciju. Detalji su u [uputi za build](BUILD_I_OKOLINE.md). |

### Dosadašnji rezultati i otvorene provjere

- Agent je uspješno pokrenuo `:app:assembleLocalDebug`, `:app:testLocalDebugUnitTest` i `:app:assemblePilotRelease`. Build ne dokazuje rad s Firebaseom na telefonu. Potpisani APK pronađen u projektu i rezultat kasnijeg Gradle builda nisu nužno APK instaliran na telefonu.
- Korisnik je potvrdio da `pilotDebug` na telefonu uredno učitava senzore i mjerenja. Za prethodno instalirani release prijavio je stari izgled prijave i poruku o staroj naponskoj povijesti. To upućuje na drugi ili stariji instalirani APK; točan izvor instaliranog APK-a i ponovni test trenutačnog releasea nisu potvrđeni.
- Korisnik je potvrdio upise oba firmwarea u novu shemu. Android test s dva računa, pravila stvarne baze, indeks, sigurnosna izolacija, graf i geste na uređaju nisu ovdje potvrđeni. Niti jedan firmware zasad ne piše `latestReadings` niti ima trajni izvanmrežni red; regulator nema novu telemetriju stanja releja.
- Prva otvorena faza je **A0**: dovršiti provjeru okolina i release potpisivanja; A1 i A2 su djelomično implementirani, ali kriteriji predaje nisu završeni. Prije uklanjanja stare baze zasebno dogovoriti migraciju, retenciju, mapiranje identiteta i prava pristupa.

## A0 · ponovljiv lokalni build

1. Otvoriti postojeći projekt u Android Studiju. Koristiti Gradle wrapper, Android SDK Platform 35, platform-tools i JDK prema repozitoriju. Gradle daemon traži JDK 21, dok `sourceCompatibility` 11 opisuje kompilaciju aplikacije. Provjeriti `gradle/gradle-daemon-jvm.properties`; postojeće verzije zabilježiti prije nadogradnji.
2. Iz korijena pokrenuti osnovne naredbe. Ako nedostaje lokalni Firebase klijentski konfiguracijski zapis, zabilježiti točan build zadatak i dovršiti konfiguraciju varijante prema B1/B3. Ne prikazivati njegov sadržaj.

   ```powershell
   .\gradlew.bat --version
   .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
   ```

3. Uvesti dvije razvojne varijante `localDebug` i `pilotDebug`. Prijedlog applicationId-a je `com.example.fanmonitor.local` i `com.example.fanmonitor.pilot`. Lokalna varijanta koristi isključivo demo-projekt, lokalni API i lažni prijenos poruka. Pilot varijanta koristi registrirani paket, Firebase projekt i HTTPS URL odgovarajućeg servisa. Inicijalizirati ovisnosti jednom prije prvog Auth/Database poziva, uključujući splash i login. Ograničiti cleartext mrežu na lokalni debug.
4. Potvrditi verziju APK-a i projekt na dijagnostičkom zaslonu ili u nesenzitivnom debug zapisu. Namjerno ugasiti emulatore. Lokalni build mora prijaviti nedostupnost. [Firebase Android postavljanje](https://firebase.google.com/docs/android/setup) · [RTDB emulator za Android](https://firebase.google.com/docs/emulator-suite/connect_rtdb)

## A1 · prijava i čitanje prema korisniku

- Graditi na postojećim Composable funkcijama. ViewModel izlaže `StateFlow` stanja zaslona. Sloj za podatke prima Auth, RTDB i HTTP klijent iz konfiguracije varijante. Za pozive upravljačkom API-ju koristi aktualan Firebase ID token. Zatvoriti listenere pri odjavi, promjeni UID-a ili nestanku uređaja iz članstva. [Compose arhitektura](https://developer.android.com/develop/ui/compose/architecture)
- Nakon prijave otvoriti indeks samo trenutačnog UID-a. Za vidljive uređaje učitati metapodatke, zadnje vrijednosti i dostupnost prema ugovoru. Povijest dohvatiti tek za otvoreni senzor. Obuhvatiti učitavanje, prazan popis, uskraćeni pristup, pogrešku mreže, zadnji poznati podatak i nepoznato vrijeme. Podatak s vremenom 0 ne prikazivati kao datum mjerenja.
- Pri registraciji ponuditi potvrdu e-maila. Po povratku iz pošte osvježiti korisnika i ID token prije prihvata poziva. Odjava otkazuje pretplate, razvezuje FCM instalaciju gdje je dostupna veza i uklanja lokalne podatke sesije. Pri promjeni računa nikad ne prikazati snimku prethodnog korisnika. [Auth na Androidu](https://firebase.google.com/docs/auth/android/manage-users)
- **Predaja B2.** Test s računom A i B, uključujući izravno otvaranje detalja poznatog tuđeg ID-ja. Zabilježiti i rezultat direktnog SDK zahtjeva. Skrivena kartica sama ne dokazuje provedbu prava.

## A2 · kartice, povijest i rad bez veze

- Početni zaslon ima kartice „Mjerač napona” i „Regulator ventilatora”. Prikazati vrijednost i jedinicu, vrijeme mjerenja, zadnju vezu uređaja te oznake „Zastarjelo”, „Uređaj nedostupan” ili „Vrijeme nepoznato” kada su primjenjive. Razlikovati i telefon bez veze od nedostupne pločice.
- Na regulatoru prikazati temperaturu, „Relej uključen/isključen” i događaje s pridruženom temperaturom. Na grafikonu povezati događaje s mjerenjem po ugovorenom vremenu. Prikazati oznaku za naknadno pristigle događaje, procijenjeno vrijeme i rupe.
- Za lokalne povijesne zapise koristiti lokalnu bazu, primjerice Room, s ključem po UID-u, uređaju, kanalu i stabilnom ID-ju. Prikaz započinje lokalnim podacima ovlaštene sesije. Učitaj zadnje razdoblje, zatim stranice na zahtjev. Za sinkronizaciju nakon izostanka koristiti poslužiteljski kursor primitka s razrješenjem jednakog vremena po ID-ju. Stari događaji mogu stići danas. Spremiti stranicu i kursor u istoj transakciji. Datum za graf dolazi iz vremena mjerenja. Pri opozivu obrisati dostupnu lokalnu kopiju i zaustaviti pretplatu. Preuzimanje ne briše poslužiteljsku povijest. [Ograničeni RTDB upiti](https://firebase.google.com/docs/database/android/lists-of-data)
- **Predaja.** Demonstrirati graf novijeg i zakašnjelog očitanja, promjenu računa, ponovljenu stranicu bez duplikata te prikaz praznog ili nepoznatog senzora.

## A3 · fizičko uparivanje

1. Gumb „Dodaj uređaj” otvara QR skener. Provjeriti verziju QR-a, identitet i otisak ključa. Oštećeni ili nepodržani QR mora imati razumljiv ishod. Ako odabrani skener koristi kameru aplikacije, zatražiti dopuštenje pri toj radnji.
2. Zatražiti ograničeni izazov prijavljenog korisnika od backenda. Prikazati uputu za fizičku potvrdu. Uspostaviti zaštićenu BLE provisioning sesiju s kodom te pločice. Koristiti Espressifovu Android biblioteku nakon zajedničke probe Security 2 na obje pločice. Za različite verzije Androida provjeriti potrebna BLE dopuštenja, uključujući runtime scan/connect na Androidu 12+ i odgovarajuće dozvole za skeniranje na starijim verzijama. [Espressifova Android biblioteka](https://github.com/espressif/esp-idf-provisioning-android) · [Bluetooth dopuštenja](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)
3. Unutar zaštićene lokalne sesije predati Wi-Fi postavke i izazov vezan uz UID. Wi-Fi lozinka živi samo koliko treba za lokalnu predaju. Pokazati odvojeno „Povezivanje na Wi-Fi”, „Čeka potvrdu uređaja”, uspjeh, istek i „Već dodijeljen”. Nakon rotacije zaslona ili ponovnog otvaranja provjeriti ishod istog pokušaja na backendu.
4. **Predaja E3.** Dva Android pokušaja za istu pločicu, pogrešna Wi-Fi lozinka, istek, prekid BLE-a, ponovljeni zahtjev i poznati javni ID bez posjeda. Konačni rezultat mora odgovarati stvarnom članstvu.

## A4 · pragovi, dijeljenje i prijenos

- Osobno pravilo ima uređaj, kanal, donji ili gornji prag, jedinicu i prag povratka. Validirati unos, uključujući hrvatski decimalni zarez. Backend sprema pravilo prijavljenog korisnika i vraća verziju primjene. Dok uređaj ne potvrdi dobivene granice, prikazati „Čeka potvrdu uređaja”. Prikaz zakašnjenja treba ostati vidljiv i nakon zatvaranja zaslona. Pravilo aplikacije ne smije mijenjati lokalni prag releja.
- Vlasnik šalje poziv na e-mail, može ga opozvati i ukloniti gosta. Za pilot primatelj može unijeti jednokratni kod iz poruke u aplikaciju nakon prijave potvrđenom adresom. Gost vidi povijest i uređuje samo vlastita pravila. Prikazati istek i opoziv bez otkrivanja postoji li drugi račun.
- Prijenos zahtijeva svježu prijavu vlasnika, potvrdu primatelja i fizički dokaz. Prije potvrde jasno navesti da prelaze mjerenja i povijest izlaza releja. Stari vlasnik i gosti nakon prijenosa gube pristup. Osobne postavke prethodnog vlasnika ne prikazivati novom.

## A5 · FCM

- Kreirati kanal upozorenja. Na Androidu 13+ zatražiti `POST_NOTIFICATIONS` uz objašnjenje pri uključivanju alarma. Registrirati instalaciju kod backenda po prijavi, osvježiti pri promjeni tokena te obraditi odjavu, ponovnu instalaciju i zamjenu računa. U logovima koristiti sažetak ishoda. [Firebase Cloud Messaging za Android](https://firebase.google.com/docs/cloud-messaging/android/get-started)
- Odabrati jedinstveno ponašanje za prvi plan i pozadinu. Za vidljivu obavijest koristiti obavijesnu poruku s minimalnim sadržajem i stabilnim ID-jem alarma, Android tagom za povezane pokušaje i referencom za detalje. U prvom planu aplikacija prikazuje jednu obavijest. U pozadini koristiti sistemski prikaz i po otvaranju ponovo provjeriti članstvo. Povijest alarma uvijek dohvatiti iz backenda.
- **Predaja B4.** Isprobati otvorenu aplikaciju, zaključan telefon, zatvoreno sučelje, odbijeno dopuštenje i opoziv. U izvještaju razlikovati FCM prihvat od stvarnog prikaza. FCM ispitati na pilot-projektu s podržanim Play services.

## A6 · završna provjera

Nakon uvođenja varijanti pokrenuti sljedeće provjere iz korijena aplikacije.

```powershell
.\gradlew.bat :app:assembleLocalDebug :app:testLocalDebugUnitTest :app:lintLocalDebug
.\gradlew.bat :app:connectedLocalDebugAndroidTest
.\gradlew.bat :app:assemblePilotDebug
```

Druga naredba traži pokrenut emulator ili spojen telefon. Izvršiti stvarno uparivanje i primanje obavijesti na pilot telefonu. Predati rezultate scenarija P4, koje su varijante izgrađene, model i verziju Androida te stvarne latencije. Nedostupnu opremu navesti uz točan neizvršeni test.
