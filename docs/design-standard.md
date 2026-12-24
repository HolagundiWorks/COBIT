# Design standard

COBIT follows the AORMS Universal Design Standard: Android's own controls in the colours, type and square shape of IBM's Carbon, and Carbon's components on the PC page. Token version 1.0.

- **Colours** are only in `Tokens.java`, as Carbon's White and Gray 100 themes. `res/values/colors.xml` and `res/values-night/colors.xml` repeat those Android draws with, and `assets/web/index.html` has the same themes as CSS variables.
- **Theme** is System, Light or Dark, in the settings. The PC page has its own choice at its foot. Changing it keeps what was typed.
- **Type** is IBM Plex Sans, with IBM Plex Mono for dimensions and results, in the sizes of `Type.java`.
- **Shape** is square. Switches, dials and other round controls stay round.
- **Controls** to touch are at least 48 dp, except those in the register.

`tests/DesignTest.java` checks the contrast of every pair of colours in both themes, that the colour files match the tokens, that no colour or type size is written elsewhere, and that the PC page has its light theme, reduced motion, forced colours and visible focus.

## Exceptions

| Standard | What is done instead | Reason |
| --- | --- | --- |
| Kotlin and Jetpack Compose | Java with Material Components (Views) | The app is built without Gradle. Moving it would be a rewrite, with no gain for the person using it. |
| Carbon's React components on the web | One page written by hand to Carbon's specifications | It comes from the phone and has to work without the internet. |
| Carbon icons only | Some icons are drawn in Carbon's style on its 32 unit grid | Carbon's set was not available when they were drawn. Replace them when it is. |
| Colours follow the theme | PDFs are always dark on white | They are for paper. |

## Not checked

TalkBack with someone who uses it, larger system text sizes, a tablet or foldable, and Windows contrast themes on a real PC.
