# Design standard

The Android screens of COBIT are Material 3 in the colours of IBM's Carbon. The PC page is Carbon throughout. The same numbers hold in ARLU, ACAL, ARTO and COBIT. The rules for every app are the [UI and UX guidelines](https://github.com/HolagundiWorks/Esti-Desktop/blob/main/docs/design/ui-ux-guidelines.md).

| Part | Size |
| --- | --- |
| Spacing | 4 dp grid |
| Corners of rectangles | 8 dp; round things are true circles, pills fully rounded |
| Font | Noto Sans everywhere: screens, PDFs, pictures and the PC page. No other font is added. On the PC page, Kannada and Devanagari letters use Noto Sans Kannada and Noto Sans Devanagari where the PC has them |
| Type | Light: 300 for text, 400 for labels, titles and small words, 300 at 18 sp and 200 at 24 sp. Sizes of `Type.java`: 11, 13, 14, 18 and 24 sp |
| Icon | 16 dp |
| Button | 28 dp tall |
| Input | 32 dp tall |
| Slider | 2 dp track, 10 dp thumb |
| Switch | 32 × 18 dp |
| Row, and touch target | 36 dp, whatever is drawn |
| Screen edge, between groups | 12 dp |
| Top bar | 40 dp |

- **Colours** are only in `Tokens.java`, as Carbon's White theme, with Carbon Blue for actions. `res/values/colors.xml` repeats those Android draws with, and `assets/web/index.html` has the same colours as CSS variables.
- **Theme** is light only, on the phone and on the PC page, whatever the phone or PC is set to. There is no dark theme and no choice of one, as decided on 25 December 2026.
- **PC page**: text 13 px, titles 14, page titles 18, small words 11. Buttons, inputs and table rows 28 px, toolbars and rows of a list 32, header 40, icons 16, square corners. One filled blue button on a page, the others outlined, and red words where something is deleted.
- **Menu**: five places on a floating bar of frosted glass (`GlassBar.java`). The page runs behind it to the foot of the screen, and a total floats just above it. COBIT's logo stays at the left of the top bar on every page, with the page's name beside it. What is under More stands two in a row.
- **Order of a menu**: the work first, then whose it is (company or contractor), then how the app looks and works, then the backup, then Use on PC, and About last with the version and the developer (`Maker.java`). In the menu of a document, what changes it comes first, what is made from it next, and Delete last.
- **Cards and icon buttons** have no background, border or elevation. Dividers and space set things apart, and tables have rules between their rows (`Table.java`).
- **Icons for words**: an action that `Popup.sign` knows an icon for is shown as that icon alone, with its name on a long press and for a screen reader. Others keep their words, as do the answers to a question.
- **Measurements** are typed on one screen: a table of the rows so far, then the description, then Nos, L, B and H, then what is being typed over the keys. Letters take the place of the numbers, at the same height, for the description.

`tests/DesignTest.java` checks the contrast of every pair of colours, that the colour file matches the tokens, that nothing brings a dark theme or another font, that no colour or type size is written elsewhere, and that the PC page has its compact sizes, reduced motion, forced colours and visible focus.

## Exceptions

| Standard | What is done instead | Reason |
| --- | --- | --- |
| Kotlin and Jetpack Compose | Java with Material Components (Views) | The app is built without Gradle. Moving it would be a rewrite, with no gain for the person using it. |
| Carbon's React components on the web | One page written by hand to Carbon's specifications | It comes from the phone and has to work without the internet. |
| Carbon's IBM Plex Sans | Noto Sans | One font for all the apps, as decided on 25 December 2026. |
| Carbon icons only | Some icons are drawn in Carbon's style on its 32 unit grid | Carbon's set was not available when they were drawn. Replace them when it is. |
| Material's touch target of 48 dp | 36 dp | The layout is ultra compact, as asked. Small targets are harder to hit for some people. |
| Buttons 28 dp tall | Keys of the calculator and keyboards are taller | They are typed on. |
| Flat surfaces | The menu is frosted glass | It floats over the page. Before Android 12 it is a plain fill. |

## Not checked

TalkBack with someone who uses it, larger system text sizes, a tablet or foldable, and Windows contrast themes on a real PC.
