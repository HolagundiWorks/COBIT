# COBIT: Contractor Billing Tool

COBIT is an Android app that turns site measurements into estimates, quotations, contracts and bills, for contractors in India. The same work can be done in the browser of a PC on the same Wi-Fi.

- **Item lists** hold items of work with a unit and a rate. "New version" copies a list under the next version number and leaves the earlier one as it was. Seven trades come with a version 0, their usual items of work without rates: civil, electrician, plumber, painter, tile layer, carpenter and waterproofing. Choose yours under Contractor; make a new version to set your rates. The items are in `assets/items.txt`. **Quotation** exports the rates of a list as a PDF, with terms and conditions you can edit. Items without a rate are left out.
- **Estimates** price the work before it starts. **Make bill** turns one into a bill, with its measurements or with the items and rates only. The estimate stays as it is.
- **Bills** are Running Account Bills, Final Bills or First and Final Bills. Each item is measured in rows of nos × length × breadth × height, in feet and inches or metres as chosen in the settings; negative nos make a deduction. A bill keeps its own copy of the rates. An item with no rate, or whose measurements do not fit its unit, is marked and left out of the total.
- **Earlier bills** are subtracted. A new running or final bill measures all work to date, and COBIT subtracts the quantities that earlier running bills of the same work and client have billed. Only finalised ones count, by date; a finalised correction copy stands in for its original. A bill that is left out because it is not finalised is named. Once the later bill is finalised, what was subtracted stays as it was. An item that is not measured is left alone. For a bill of new work only, choose **New work only** and nothing is subtracted: bills made from site measurements start that way, and so do all bills from before 2.6.
- **Only the sizes an item needs** are asked for, following its unit and name: painting asks for length and height, flooring for length and breadth. A size can be **fixed** for an item, such as the 9" thickness of a brick wall, and steel can be measured by diameter. A size box takes a calculation such as `2+3+(4×3)−6`; the result becomes the size and the calculation is noted in the description.
- **Round up**, for each item of a bill in feet and inches, bills lengths up to the next 3", 6", 9" or 12". The sizes measured stay on record and are printed. Metres have two decimals.
- **Material lists** name what a trade needs for a job, with quantity, size or grade, IS standard, make and model. They start from the usual materials of the seven trades, in `assets/materials.txt`. The makes offered are suggestions, "or equal", and the standards should be checked against the current BIS list.
- **Clients** have a list of their own, with address and GSTIN. Choosing one puts those details on the document, and each client shows what was made for them.
- **Contracts** come in five types: civil works, labour, item rate, with material, and unit rate. Each starts with materials and twenty terms usual in India, all of which can be edited, and is edited in four levels: client, rates, materials, terms. "New version" copies a contract and says which levels it changes; a finalised version stays as it was. One can be made from an estimate, with its quantities and discount. **The terms are a general draft and not legal advice. Have them checked by a lawyer before anyone signs.**
- **Status**: every bill, estimate and contract is a Draft, Under processing or Finalised. A finalised one cannot be edited until its status is changed again, and a finalised bill keeps the client details it was billed with. The PDF says so while it is not final.
- **Discount**: a percentage off the final amount.
- **Financial years** run from April to March. Bills and estimates are listed by year and numbered from 1 in each.
- **Contractor** holds the business name, contact person, registration number, phone, email, address and logo, printed at the top of every PDF saved with letterhead.
- **Amounts exclude GST and all other taxes.** The bill is not a tax invoice, and says so.
- **Settings** choose metric or imperial for every bill and estimate that is not finalised, the terms of quotations, and the daily backup.
- **Use on PC** serves the same screens to a browser at the address, and with the six-digit code, the phone shows. Nothing is installed on the PC and nothing leaves the network. The page is served over HTTPS; see [Security](#security). It switches itself off after two hours without use.

Every PDF is saved **with letterhead** or **without**. Without it, the top 42 mm of every page is left clear, to print on your own letterhead paper. PDFs go to Downloads/COBIT on the phone and can be shared with WhatsApp or another app.

## Site measurements

Every contract has a **project code**, such as `P26001`. All versions of a contract share it.

1. Finalise the contract, then tap **Send rate list**. This makes one `.json` file with the project, its items and their rates. Send it by WhatsApp or any other way, and give the site engineer the code.
2. The engineer opens the file with ARTO, enters the code, measures against the items and sends the file back.
3. Open that file with COBIT on the phone, or with **Site measurements** in the bills on the PC. COBIT shows the project, client and amount before it makes the bill.

Two contractors can have the same code, so COBIT also checks a hidden identity in the file. It refuses the project of another contractor, a wrong code, and items that are not in the contract. Rates always come from the contract stored here, never from the file. The same measurements sent again update their bill until it is finalised.

### GPS tag and correction copies

With **GPS** switched on, a measurement recorded within a good fix is sealed with its place and time by a key that stays in the phone. Changing a size removes the tag; changing the description does not. To correct a tagged sheet, make a **correction copy**: the original stays as it was, and the copy highlights every row added, changed or taken out, with the original figures under it.

The tag shows that the figures were not altered after they were recorded on that phone. It does not prove who recorded them, and places from an app that fakes locations are refused only where Android reports them.

## Backup

**Daily backup** is on from the start. On each day with changes it saves one file in Downloads/COBIT and keeps the last 30. **Connect**, beside Google Drive in the settings, also keeps one file, `COBIT backup.json`, up to date in a folder you choose there. It needs the Google Drive app, signed in, on the phone. COBIT is given that one file and sees nothing else in your Drive.

**Backup**, in the settings of the phone or on the Contractor page of the PC, saves the contractor's details, logo, terms, clients, bills, estimates, contracts, item lists and material lists as one JSON file. Restoring it replaces what is on the phone, of which a copy is saved in Downloads/COBIT first. Set a **Backup password** in the settings to encrypt the files. [ARLU](https://github.com/HolagundiWorks), The Architect's Launcher, also includes COBIT in its backups if both are signed with the same key.

## Security

- **On the phone** everything entered is encrypted with AES-256-GCM. The key is sealed by one in Android's key store that cannot leave the phone (`Vault.java`). Data from earlier versions is taken over once, after it was read back and compared. If the phone loses its key, as a reset of its security can cause, only a backup brings the data back.
- **On the network** the PC page is HTTPS only, TLS 1.2 or 1.3, with a self-signed certificate made on the phone (`Tls.java`, `SelfSigned.java`). No authority vouches for an address inside a home or office, so the browser warns once; the phone shows the certificate's SHA-256 fingerprint to compare. The page still needs the six-digit code.
- **Backups** are encrypted once a password is set (PBKDF2 with 200,000 rounds, AES-256-GCM). Without one, whoever has the file can read it. A forgotten password cannot be recovered.
- PDFs, rate lists and measurement files that are sent to others are not encrypted.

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

The phone app is laid out for an upright screen. The PC page follows the component specifications of the [Carbon Design System](https://carbondesignsystem.com/) v11, written by hand so that it needs no internet. The app is Material 3 in Carbon's colours. Both have one light theme. [docs/design-standard.md](docs/design-standard.md) says how, and lists the exceptions.

## Licence

COBIT is open source under the [Apache License 2.0](LICENSE). See also [NOTICE](NOTICE).

## Developer

Developed by Holagundi Works, [office@hcworks.in](mailto:office@hcworks.in). Source code: [github.com/HolagundiWorks](https://github.com/HolagundiWorks).

## Third-party assets

- [Noto Sans](assets/NotoSans-LICENSE.txt), SIL Open Font License
- [Material Symbols](assets/MaterialSymbols-LICENSE.md) and [Carbon icons](assets/Carbon-Icons-LICENSE.txt), Apache 2.0
- The libraries in `libs.txt`, mostly Apache 2.0
- The calculation rules in `ArchiCalc.java` are ported from [Archi-Calc](https://github.com/HolagundiWorks/Archi-Calc), Apache 2.0
