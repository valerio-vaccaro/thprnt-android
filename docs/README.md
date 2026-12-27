# thprnt - Thermal printer: user guide

This guide covers version 0.0.1. For printing from your own app or a script, see the [README](../README.md).

- [First setup](#first-setup)
- [Home screen](#home-screen)
- [Saved printers](#saved-printers)
- [Print preview](#print-preview)
- [Printing images](#printing-images)
- [Adjusting images](#adjusting-images)
- [QR codes and barcodes](#qr-codes-and-barcodes)
- [Printing PDF files and documents](#printing-pdf-files-and-documents)
- [Printing from other apps](#printing-from-other-apps)
- [Settings](#settings)
- [Problems and solutions](#problems-and-solutions)

## First setup

<img src="images/choose-printer.png" width="260" align="right" alt="List for choosing a printer">

1. Turn the printer on and load paper.
2. Tap **Choose printer** and pick how it is connected:
   - **Bluetooth:** the first time, tap *Allow Bluetooth access…*. Paired printers then appear in the list. If
     yours is missing, tap *Pair a new Bluetooth printer…*; the PIN is usually `0000` or `1234`. Then come
     back and open the list again.
   - **USB:** connect the printer with an OTG cable before you open the list.
   - **Network:** tap *Network printer…* and enter its address, such as `192.168.1.50`. The port is 9100
     unless you add another one, as in `192.168.1.50:9101`.
3. Open the settings with the button at the top right and check **Paper width**.
4. Tap **Print test page**. All dashes of a line must fit on one line, and you should be able to tear the
   paper below the barcode. If not, see [Paper](#paper).

<br clear="right">

## Home screen

<img src="images/home.png" width="260" align="right" alt="Home screen">

| Part | What it does |
|---|---|
| Top bar | app version, and the button that opens the settings |
| Printer card | the printer in use, its address and paper width |
| **Choose printer** | adds another printer or changes to a new one |
| **Print test page** | prints text, a QR code and a barcode at once |
| **Image** | picks a photo, logo or screenshot |
| **PDF or document** | picks a PDF, Word, ODT, HTML or text file |
| **QR code or barcode** | makes and prints codes, see [below](#qr-codes-and-barcodes) |
| **Text to print** | type or paste something, then tap **Print text** |
| **Saved printers** | every printer you have used |
| **Print from other apps** | opens Android's print settings |

Everything except the test page opens a preview first.

The app follows Android's dark mode (Android 10 and newer):

<img src="images/dark-mode.png" width="200" alt="Home screen in dark mode">

<br clear="right">

## Saved printers

<img src="images/rename-printer.png" width="260" align="right" alt="Renaming a printer">

Each printer you choose is added to **Saved printers** on the home screen.

- **Use a printer:** tap it. It stays selected, also for prints from other apps.
- **Rename it:** tap the pencil, type a name such as *Kitchen* and tap *OK*.
- **Remove it:** tap the pencil, then *Remove*.

The **paper width** is saved for each printer, so you can switch between a 58 mm and an 80 mm model without
opening the settings. All other settings apply to every printer.

<br clear="right">

## Print preview

<img src="images/switch-printer.png" width="260" align="right" alt="Choosing another printer in the preview">

The preview shows the dots that will be printed, including the blank space at the end.

- **Printer name at the top:** tap it to print on another saved printer.
- **Paper length:** an estimate for one copy.
- **Portrait, Landscape, Automatic:** shown for images and PDF files, see below.
- **Adjust image…:** contrast, dithering and more, see [Adjusting images](#adjusting-images).
- **− and +:** number of copies, up to 99.
- **Settings:** opens the app. When you come back, the preview uses your changes.
- **Print:** sends the job. The window closes when the printer has received it, or shows what went wrong.

Very long prints show only their beginning. The whole content is still printed.

<br clear="right">

## Printing images

| Portrait | Landscape |
|---|---|
| <img src="images/image-portrait.png" width="260" alt="Image across the paper"> | <img src="images/image-landscape.png" width="260" alt="Image along the paper"> |

- **Portrait** prints the image upright, as wide as the paper.
- **Landscape** turns it by 90 degrees. Its width runs along the roll, so a wide photo becomes much larger.
- **Automatic** turns only images that are wider than high.

Your choice counts for this print. The one that is selected at the start comes from the settings.

## Adjusting images

<img src="images/adjust-image.png" width="260" align="right" alt="Adjusting contrast in the preview">

A thermal printer prints only black dots, so the app has to turn colors into patterns of dots. Tap
**Adjust image…** in the preview of an image or PDF to control how. The preview changes at once.

- Changes count for this print only.
- **Save as default** keeps them for the next prints.
- **Undo changes** goes back to your settings.

The same controls are in the settings under *Image quality*, with a sample.

| Control | What it does |
|---|---|
| Dithering | How greys are drawn, see the next table. |
| Brightness | Lower values make the greys darker. |
| Contrast | Higher values separate dark and light parts more. |
| Automatic contrast | Uses the full range from black to white. Good for pale scans and grey photos of paper. |
| Color conversion | *Natural* follows the eye. *Dark colors* prints every color dark, *Light colors* every color light. A *filter* makes its own color light and the others dark: a red filter removes red stamps or lines. |
| Sharpness | Makes edges and small text crisper. |
| Black limit | Only for dithering *None*: how dark a grey must be to print black. |
| Image width, Image position | Prints smaller than the paper, at the left, center or right. |
| Invert | Swaps black and white. |
| Mirror | Swaps left and right, for stencils and transfers. |

| Dithering | Good for |
|---|---|
| Floyd–Steinberg | photos; the default |
| Atkinson | drawings and photos that print too dark; brighter, with clean whites |
| Stucki | photos with fine detail |
| Ordered pattern | screenshots and charts with even areas |
| Newspaper dots | printers that smear fine dots, and as an effect |
| None | logos, line art, small PDF text |

<br clear="right">

## QR codes and barcodes

| Types | Form | Wi-Fi |
|---|---|---|
| <img src="images/codes.png" width="240" alt="Buttons for the code types"> | <img src="images/codes-form.png" width="240" alt="Form with live preview"> | <img src="images/code-wifi.png" width="240" alt="QR code for Wi-Fi access"> |

1. Tap **QR code or barcode** on the home screen, then the type.
2. Fill in the content. The code appears as soon as it is valid; otherwise a message says what is wrong.
3. Add a title if you like, and tap **Print**.

| Type | Content |
|---|---|
| QR code, Aztec | any text or link |
| Data Matrix | text without unusual letters; very small, for labels and parts |
| PDF417 | longer texts, on tickets and shipping labels |
| Code 128 | letters, digits and signs; the best choice for your own numbers |
| EAN-13, EAN-8, UPC-A, UPC-E | product numbers; the check digit is added for you |
| Code 39, Code 93 | capital letters, digits and a few signs |
| ITF | digits, an even number of them |
| Codabar | digits, for libraries and laboratories |

2D codes can also hold ready-made contents. Choose them under **Content**: *Wi-Fi access*, *Contact*, *E-mail*,
*Phone call* or *SMS*. Phones then offer to join the network, save the contact and so on.

| Option | Meaning |
|---|---|
| Size | *Automatic* suits most cases. Make the code larger if it does not scan. |
| Error correction | QR codes only. Higher levels survive scratches but make the code finer. |
| Bar height, Print the content below the bars | Barcodes only. |

## Printing PDF files and documents

### PDF

| Whole page | Content only |
|---|---|
| <img src="images/pdf-whole-page.png" width="260" alt="Whole Letter page"> | <img src="images/pdf-content-only.png" width="260" alt="Page without margins"> |

By default every page is printed whole, with the same proportions as the original: an A4 page stays an A4 page,
only smaller. On 58 mm paper the print is 48 mm wide, less than a quarter of A4, so normal text becomes very
small. To make it readable:

- set **PDF page format** to *Content only*, which removes the margins, or
- use a printer with 80 mm or 110 mm paper, or
- open the original as a Word or ODT file, if you have it.

Empty pages are skipped. Password-protected files cannot be printed. PDF printing needs Android 5 or newer.

### Word, ODT, HTML and text

<img src="images/word-document.png" width="260" align="right" alt="Preview of a Word document">

These are printed as running text that fits the paper width, in a readable size, and not as pages.

| Kept | Left out |
|---|---|
| headings (Word, ODT) | pictures |
| list items | fonts and colours |
| tables; two columns are aligned to both edges (Word, ODT) | page breaks, headers, footers, footnotes |
| bold paragraphs and alignment (Word) | |

To print a document exactly as it looks, or for other types (old `.doc`, RTF, spreadsheets, presentations), save it
as PDF in its own app and print that.

<br clear="right">

## Printing from other apps

### Share menu

<img src="images/share-menu.png" width="260" align="right" alt="Share menu with thprnt">

Tap *Share* in any app and pick **Print on thermal printer**. It takes text, links, images, PDF files, Word and ODT
documents. The preview opens. File managers also offer the app under *Open with*.

<br clear="right">

### Android's print dialog

<img src="images/print-dialog.png" width="260" align="right" alt="Android print dialog">

Android 5 and newer. Do this once:

1. Tap **Turn on in Android print settings** on the home screen.
2. Open *thprnt - Thermal printer* and turn it on.

From then on, choose *Print* in any app and pick your printer at the top.

- **Paper size:** *A4*, *Letter* and *Legal* print whole pages in their own proportions. The *roll* sizes lay the page
  out for your paper: text stays readable and blank space at the end is left out.
- **Orientation:** *Landscape* turns the pages along the roll.

The first time, Android warns that the document may pass through servers. That is a standard text for every
print service. This app sends it straight to your printer.

<br clear="right">

## Settings

Open them with the button at the top right of the home screen. Changes are saved at once.

| | | | |
|---|---|---|---|
| <img src="images/settings-1.png" width="200" alt="Paper settings"> | <img src="images/settings-2.png" width="200" alt="Image quality with a sample"> | <img src="images/settings-3.png" width="200" alt="More image settings"> | <img src="images/settings-4.png" width="200" alt="Text, other apps and about"> |

### Paper

| Setting | Default | Meaning |
|---|---|---|
| Paper width | 58 mm (384 dots) | Printable width. Saved for each printer. If the right side is cut off on 80 mm paper, try *80 mm narrow*. |
| Space at the end | 20 mm | Blank paper after each copy, from 0 to 80 mm. Increase it if you tear or cut through the last lines. |
| Extra space after images | 15 mm | Added to the space at the end when an image or PDF page is printed last, so they get 35 mm in total. |
| Cut automatically | off | Cuts after each copy, on printers with a cutter. |
| Print strength | Printer's own | How long the print head heats. *Dark* helps with pale paper but is slower and uses more battery. Not every printer supports it. |

<img src="images/end-space.png" width="240" alt="Choosing the space at the end"> <img src="images/page-format.png" width="240" alt="Choosing the PDF page format">

### Images and documents

| Setting | Default | Meaning |
|---|---|---|
| Orientation | Portrait | Selected at the start of each preview, and used for prints without a preview. |
| PDF page format | Same as the document | *Same as the document* keeps each page's own proportions. *A4*, *Letter* and *Legal* fit every page onto a sheet of that format. *Content only* removes the margins. |
| Enlarge small images | off | Stretches small images to the full paper width. |

### Image quality

The starting values for every image and PDF page, explained under [Adjusting images](#adjusting-images). The sample
at the top shows the effect on colors, greys and fine lines.

### Text

These are used for text you type, text files and documents, and for other apps that do not ask for their own style.

| Setting | Default | Meaning |
|---|---|---|
| Text size | Normal | *Normal* fits 32 characters per line on 58 mm paper and 48 on 80 mm. |
| Alignment | Left | Left, center or right. |
| Bold | off | Prints all text in bold. |

### Other apps

| Setting | Default | Meaning |
|---|---|---|
| Print in the background | on | Lets other apps print without showing anything. Turn it off if you do not use automation. |
| Android print settings | | Opens the page where you turn on the print service. |

### About

- **Version:** the version of the app. It is also shown on the home screen.
- **Guide and source code:** opens the project page.
- **Reset settings:** goes back to the defaults. Saved printers keep their names and paper widths.

## Problems and solutions

| Problem | Solution |
|---|---|
| The last lines are above the tear bar | Increase **Space at the end**, or **Extra space after images** if it happens only with images. |
| Too much blank paper | Reduce **Space at the end**. |
| *Cannot connect to the printer* | Check that it is on, paired, in range and not connected to another phone. |
| *Cannot reach the printer at …* | The phone and the printer must be in the same network. Check the address on the printer's own test page. |
| *The printer stopped responding* | Check paper, cover and battery, then print again. |
| The right side is missing or lines wrap | Choose the correct **Paper width**. |
| The print is pale | Charge the battery, try **Print strength** *Dark*, or lower the **Brightness** of images. |
| Strange characters at the start | Set **Print strength** back to *Printer's own*. |
| A code does not scan | Choose a larger **Size** or less content. |
| PDF text is too small | See [PDF](#pdf). |
| The printer is not in Android's print dialog | Choose a printer in the app and turn on the print service. |
| *This type of file cannot be printed* | Save the file as PDF and print that. |
| A Bluetooth printer never connects | Printers that only support Bluetooth LE do not work with this app. |
