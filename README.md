# COBIT: Contractor Billing Tool

COBIT is an Android app that turns site measurements into estimates, quotations, contracts and bills, for contractors in India. The same work can be done in the browser of a PC on the same Wi-Fi.

- **Item lists** hold items of work with a unit and a rate. "New version" copies a list under the next version number and leaves the earlier one as it was. Seven trades come with a version 0, their usual items of work without rates: civil, electrician, plumber, painter, tile layer, carpenter and waterproofing. Choose yours under Contractor; make a new version to set your rates. The items are in `assets/items.txt`. **Quotation** exports the rates of a list as a PDF, with terms and conditions you can edit. Items without a rate are left out.
- **Estimates** price the work before it starts. **Make bill** turns one into a bill, with its measurements or with the items and rates only. The estimate stays as it is.
- **Bills** are Running Account Bills, Final Bills or First and Final Bills. Each item is measured in rows of nos × length × breadth × height, in feet and inches or metres as chosen in the settings; negative nos make a deduction. A bill keeps its own copy of the rates. An item with no rate, or whose measurements do not fit its unit, is marked and left out of the total. Bills do not deduct what earlier running bills have billed.
- **Clients** have a list of their own, with address and GSTIN. Choosing one puts those details on the document, and each client shows what was made for them.
- **Contracts** come in five types: civil works, labour, item rate, with material, and unit rate. Each starts with materials and twenty terms usual in India, all of which can be edited, and is edited in four levels: client, rates, materials, terms. "New version" copies a contract and says which levels it changes; a finalised version stays as it was. One can be made from an estimate, with its quantities and discount. **The terms are a general draft and not legal advice. Have them checked by a lawyer before anyone signs.**
- **Status**: every bill, estimate and contract is a Draft, Under processing or Finalised. A finalised one cannot be edited until its status is changed again, and a finalised bill keeps the client details it was billed with. The PDF says so while it is not final.
- **Discount**: a percentage off the final amount.
- **Financial years** run from April to March. Bills and estimates are listed by year and numbered from 1 in each.
- **Contractor** holds the business name, contact person, registration number, phone, email, address and logo, printed at the top of every PDF.
- **Amounts exclude GST and all other taxes.** The bill is not a tax invoice, and says so.
- **Settings** choose metric or imperial for every bill and estimate that is not finalised, the terms of quotations, and the daily backup.
- **Use on PC** serves the same screens to a browser at the address, and with the six-digit code, the phone shows. Nothing is installed on the PC and nothing leaves the network. The page is plain HTTP, so use it only on a Wi-Fi you trust. It switches itself off after two hours without use.

PDFs go to Downloads/COBIT on the phone and can be shared with WhatsApp or another app.

## Backup

**Daily backup** is on from the start. On each day with changes it saves one file in Downloads/COBIT and keeps the last 30. **Connect**, beside Google Drive in the settings, also keeps one file, `COBIT backup.json`, up to date in a folder you choose there. It needs the Google Drive app, signed in, on the phone. COBIT is given that one file and sees nothing else in your Drive.

**Backup**, in the settings of the phone or on the Contractor page of the PC, saves the contractor's details, logo, terms, clients, bills, estimates, contracts and item lists as one JSON file. Restoring it replaces what is on the phone, of which a copy is saved in Downloads/COBIT first. The files are not encrypted. [ARLU](https://github.com/HolagundiWorks), The Architect's Launcher, also includes COBIT in its backups if both are signed with the same key.

## Build on Windows

The app is plain Java with Material Components, built directly with the Android SDK tools, without Gradle. Place these in `tools`, which is not committed:

```text
tools/jdk/<JDK 17 distribution>/
tools/build-tools/android-14/        aapt2.exe, d8.bat, zipalign.exe, apksigner.bat
tools/platform/android-12/android.jar
tools/libs/                          the files listed in libs.txt, with their sizes and addresses
```

Then:

```powershell
.\Build-Cobit.ps1
.\Test-Cobit.ps1
adb install -r COBIT.apk
```

`Build-Cobit.ps1 -Trial` makes `out\CobitTrial.apk`, a copy with data of its own that installs beside the real app.

The first build makes a signing key, `signing.jks`, which is not committed. Keep it: an update installs only if it is signed with the same key.

## Design

The phone app is laid out for an upright screen. It uses Material components, the PC page the component specifications of the [Carbon Design System](https://carbondesignsystem.com/) v11, written by hand so that it needs no internet. Both use the colours of Carbon's Gray 100 theme.

## Developer

Developed by [HolagundiWorks](https://github.com/HolagundiWorks).

## Third-party assets

- [Google Sans Flex](assets/GoogleSansFlex-LICENSE.txt) and [IBM Plex Sans](assets/IBMPlexSans-LICENSE.txt), SIL Open Font License
- [Material Symbols](assets/MaterialSymbols-LICENSE.md) and [Carbon icons](assets/Carbon-Icons-LICENSE.txt), Apache 2.0
- The libraries in `libs.txt`, mostly Apache 2.0
- The calculation rules in `ArchiCalc.java` are ported from [Archi-Calc](https://github.com/HolagundiWorks/Archi-Calc), Apache 2.0
