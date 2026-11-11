# Futsal Ekipe – osobna Android aplikacija

Cijela aplikacija je u `app/src/main/assets/index.html` i radi na mobitelu bez prijave.
Igrači, ocjene i povijest spremaju se samo na tvoj mobitel.
GitHub sam izgradi APK svaki put kad nešto promijeniš u repozitoriju.

## Prvo postavljanje (jednom)

1. github.com > **+** > **New repository** > ime `futsal-ekipe` > **Private** (obavezno, jer je u projektu lozinka za ključ) > **Create repository**.
2. **Settings > Actions > General > Workflow permissions** > **Read and write permissions** > **Save**.
3. **Code** > **uploading an existing file** > povuci sav sadržaj raspakiranog zipa (i folder `.github`) > **Commit changes**.
4. **Actions** > pričekaj zelenu kvačicu (3–5 min).
5. **Releases** (desno na početnoj stranici repozitorija) > `futsal-ekipe.apk`.

## Instalacija

Otvori github.com na mobitelu (prijavljen), Releases > futsal-ekipe.apk > preuzmi > otvori >
dopusti instalaciju iz ovog izvora > Instaliraj. Ako Play Protect upozori: Više pojedinosti > Svejedno instaliraj.
(Ili preuzmi APK na računalu i pošalji si ga.)

## Nova verzija

Kad dobiješ novi `index.html` od Claudea: otvori `app/src/main/assets/`, **Add file > Upload files**,
učitaj novi `index.html` > **Commit changes**. GitHub napravi novi APK, instaliraš ga preko starog.
Podaci ostaju jer je ključ za potpisivanje isti.

## Važno

- Podaci su samo na mobitelu. U aplikaciji: Postavke > Izvezi podatke (npr. na Google Disk), barem jednom mjesečno.
  Aplikacija te podsjeti kad je kopija starija od mjesec dana.
- Ako deinstaliraš aplikaciju, podaci se brišu. Novu verziju uvijek instaliraj preko stare, ne briši staru.
