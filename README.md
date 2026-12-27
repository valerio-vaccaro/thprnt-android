# thprnt - Thermal printer

An Android app that lets any other app print on a portable ESC/POS thermal printer, such as the
GOOJPRT 58 mm and 80 mm models. It runs on Android 2.3 (API 9) and newer.

- **Connections:** Bluetooth (classic serial port), USB cable (OTG, Android 3.1+), network (port 9100)
- **Content:** text in any language, images, PDF (Android 5+), Word (.docx), ODT and HTML text, QR codes,
  Data Matrix, Aztec, PDF417, barcodes, raw ESC/POS
- **Images:** six kinds of dithering, brightness, contrast, sharpness and color conversion, with a live preview
- **Paper:** 58 mm (384 dots), 80 mm (576 or 512 dots) and 110 mm (832 dots)

<img src="docs/images/home.png" width="240" alt="Home screen"> <img src="docs/images/image-landscape.png" width="240" alt="Preview of an image in landscape"> <img src="docs/images/settings-1.png" width="240" alt="Settings">

**[User guide](docs/README.md)** with every screen and setting · [Privacy policy](PRIVACY.md) ·
Publishing on [F-Droid](fdroid/README.md) and [Google Play](play/README.md)

## Set up

1. Pair the printer in Android's Bluetooth settings. The PIN is usually `0000` or `1234`.
2. Open thprnt, tap **Choose printer** and pick it.
3. Set the paper width in the settings (top right) if it is not 58 mm, then tap **Print test page**.

## Print from any app, without code

- **Share menu:** share text, images, a PDF or a document and pick *Print on thermal printer*. You get a preview first.
- **Android's print dialog** (Android 5+): turn the service on in Android's print settings. The app has a
  button for that page. The printer then appears wherever an app offers *Print*.

## Print from your own app

Everything uses the action `io.github.valerio_vaccaro.thprnt.action.PRINT` and the same extras.

| Way | Shows something | Tells you the result |
|---|---|---|
| Activity | small progress window | yes, activity result |
| Broadcast | no | no, errors appear as a toast |
| Bound service | no | yes, reply message |
| `thprnt://` link | preview to confirm | no |

The user can turn off the two background ways (broadcast and service) in the app.

### Activity

```java
Intent i = new Intent("io.github.valerio_vaccaro.thprnt.action.PRINT")
        .putExtra("text", "Hello")
        .putExtra("qr", "https://example.com");
startActivityForResult(i, 1); // RESULT_OK, or RESULT_CANCELED with the String extra "error"
```

To print a file, pass its address and give access to it:

```java
i.setDataAndType(uri, "image/png").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
```

### Broadcast

```java
sendBroadcast(new Intent("io.github.valerio_vaccaro.thprnt.action.PRINT")
        .setPackage("io.github.valerio_vaccaro.thprnt") // required since Android 8
        .putExtra("text", "Printed in the background"));
```

From a computer, or from Tasker and similar tools with the same values:

```sh
adb shell am broadcast -a io.github.valerio_vaccaro.thprnt.action.PRINT -p io.github.valerio_vaccaro.thprnt --es text Hello
```

Android can delay background jobs while the device is in battery saving mode.

### Bound service

Bind to `io.github.valerio_vaccaro.thprnt/.PrintApiService` and send a `Message` with `what = 1`, your own id in
`arg1`, the extras as data and a `replyTo` messenger. The reply has `what = 2`, the same `arg1`,
`arg2 = 0` for success or `1` for failure, and an `error` string in its data.

```java
Message m = Message.obtain(null, 1, 42, 0);
m.setData(extras);
m.replyTo = new Messenger(replyHandler);
new Messenger(binder).send(m);
```

Call `grantUriPermission("io.github.valerio_vaccaro.thprnt", uri, FLAG_GRANT_READ_URI_PERMISSION)` first if the
extras contain a content address. Stay bound until the reply arrives.

Apps that target Android 11 or newer must declare the package to be able to bind:

```xml
<queries><package android:name="io.github.valerio_vaccaro.thprnt" /></queries>
```

### Link

`thprnt://print?text=Hello&align=center&qr=12345` works from web pages. It accepts the text, code,
`document`, `copies`, `feed` and `cut` extras.

### Extras

Numbers and booleans may also be sent as strings.

| Extra | Type | Meaning |
|---|---|---|
| `text` or `android.intent.extra.TEXT` | String | text to print |
| `align` | String | `left`, `center` or `right`, instead of the app's setting |
| `size` | int | text size from 1 to 8, instead of the app's setting |
| `bold`, `underline` | boolean | text style |
| `orientation` | String | images and PDF: `portrait`, `landscape` (turned by 90°) or `auto` (turned if wide), instead of the app's setting |
| `dither`, `colors`, … | | look of images, see [Images](#images) |
| intent data, `android.intent.extra.STREAM` | Uri | image, PDF, .docx, .odt, HTML or text file |
| `image` | byte[], or address as String | image; keep byte arrays well below 1 MB |
| `barcode`, `barcode_type` | String | `CODE_128` (default), `EAN_13`, `EAN_8`, `UPC_A`, `CODE_39`, `ITF`, `PDF_417`, … |
| `qr` | String | QR code |
| `raw`, `raw_base64` | byte[], String | ESC/POS bytes sent unchanged |
| `document` | String | JSON document, see below |
| `copies` | int | 1 to 99 |
| `feed` | int | blank lines at the end, instead of the app's setting in millimetres |
| `cut` | boolean | cut at the end, instead of the app's setting |
| `preview` | boolean | activity only: ask before printing |

One request can hold several of these. They print in this order: document, text, files, barcode, QR
code, raw. Use a document for any other order.

### Documents

`document` is a JSON list. A plain string is a line of text.

```json
[
  {"type": "text", "text": "My Shop", "align": "center", "size": 2, "bold": true},
  {"type": "line"},
  {"type": "columns", "left": "2 x Coffee", "right": "2.40"},
  "Thank you!",
  {"type": "image", "uri": "content://…", "width": 200},
  {"type": "qr", "data": "https://example.com", "width": 240},
  {"type": "barcode", "data": "5901234123457", "format": "EAN_13", "height": 80, "label": true},
  {"type": "feed", "lines": 2},
  {"type": "cut"}
]
```

An `image` takes `uri` or `base64`, `orientation` and everything listed under [Images](#images) except
`image_width`. `qr` and `barcode` take `level` for the error correction of QR codes: `L` (default), `M`, `Q` or `H`.
A `raw` item takes `base64`. Widths and
heights are in printer dots, 8 per millimetre. `text`, `columns`, `image`, `qr` and `barcode` take `align`.

### Images

These work as extras, for images and PDF pages, and in `image` items. What is missing comes from the app's settings.

| Name | Values |
|---|---|
| `dither` | `none`, `floyd`, `atkinson`, `stucki`, `ordered`, `halftone`; also `true` or `false` |
| `colors` | `natural`, `average`, `dark`, `light`, `red`, `green`, `blue` |
| `brightness`, `contrast` | -100 to 100 |
| `auto_contrast`, `invert`, `mirror` | boolean |
| `sharpen` | 0 (off) to 3 |
| `threshold` | 5 to 95, percentage of white below which greys print black; only with `none` |
| `image_width` | 10 to 100, percentage of the paper width |

## Build

You need a JDK (17 or newer) and the Android SDK with platform 36.

```sh
./build.sh            # tests, lint and release APK in dist/
./build.sh debug      # debug APK only
./build.sh install    # release APK, installed over adb
./build.sh bundle     # signed app bundle for Google Play
```

Without your own key the APK is signed with your machine's debug key, which is fine for personal use.
To use your own, set `THPRNT_KEYSTORE`, `THPRNT_KEYSTORE_PASSWORD` and `THPRNT_KEY_ALIAS`.

### GitHub Actions

`.github/workflows/build.yml` builds the APK on every push and pull request and attaches it to the run.
Pushing a tag such as `v0.0.1` also creates a GitHub release with the APK. The tag must match
`versionName` in `app/build.gradle`.

Add the secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD` and `KEY_ALIAS` so that new versions can
install over old ones. Without them each run signs with a different throwaway key.

### F-Droid

See [fdroid/README.md](fdroid/README.md) for how to publish and release new versions.

## License

[MIT](LICENSE). Barcodes are made with [ZXing](https://github.com/zxing/zxing) (Apache-2.0).
