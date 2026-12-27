package io.github.valerio_vaccaro.thprnt;

import android.annotation.TargetApi;
import android.os.ParcelFileDescriptor;
import android.print.PrintAttributes;
import android.print.PrinterCapabilitiesInfo;
import android.print.PrinterId;
import android.print.PrinterInfo;
import android.printservice.PrintJob;
import android.printservice.PrintService;
import android.printservice.PrinterDiscoverySession;

import java.io.File;
import java.util.Collections;
import java.util.List;

/** Adds the printer to Android's own print dialog. Enabled from Android 5, which can read PDFs. */
@TargetApi(21)
public class SystemPrintService extends PrintService {
    private static final int[] LENGTHS_MM = {100, 200, 300, 600};

    @Override
    protected PrinterDiscoverySession onCreatePrinterDiscoverySession() {
        return new PrinterDiscoverySession() {
            @Override public void onStartPrinterDiscovery(List<PrinterId> priority) {
                addPrinters(Collections.singletonList(printer()));
            }

            @Override public void onStartPrinterStateTracking(PrinterId id) {
                addPrinters(Collections.singletonList(printer()));
            }

            @Override public void onStopPrinterDiscovery() {}

            @Override public void onValidatePrinters(List<PrinterId> ids) {}

            @Override public void onStopPrinterStateTracking(PrinterId id) {}

            @Override public void onDestroy() {}
        };
    }

    private PrinterInfo printer() {
        Prefs prefs = new Prefs(this);
        PrinterId id = generatePrinterId("thermal");
        PrinterCapabilitiesInfo.Builder caps = new PrinterCapabilitiesInfo.Builder(id)
                .addResolution(new PrintAttributes.Resolution("203", "203 dpi", 203, 203), true)
                .setColorModes(PrintAttributes.COLOR_MODE_MONOCHROME, PrintAttributes.COLOR_MODE_MONOCHROME)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS);
        caps.addMediaSize(PrintAttributes.MediaSize.ISO_A4, true)
                .addMediaSize(PrintAttributes.MediaSize.NA_LETTER, false)
                .addMediaSize(PrintAttributes.MediaSize.NA_LEGAL, false);
        int printableMils = prefs.dots() * 1000 / 203;
        for (int mm : LENGTHS_MM) {
            caps.addMediaSize(new PrintAttributes.MediaSize("roll" + prefs.paperMm() + "x" + mm,
                    prefs.paperMm() + " mm roll, up to " + mm / 10 + " cm",
                    printableMils, Math.round(mm / 0.0254f)), false);
        }
        String name = prefs.name().length() > 0 ? prefs.name() : getString(R.string.app_name);
        return new PrinterInfo.Builder(id, name,
                prefs.type() == null ? PrinterInfo.STATUS_UNAVAILABLE : PrinterInfo.STATUS_IDLE)
                .setCapabilities(caps.build())
                .build();
    }

    @Override
    protected void onPrintJobQueued(PrintJob job) {
        ParcelFileDescriptor pdf = job.getDocument().getData();
        PrintAttributes.MediaSize media = job.getInfo().getAttributes().getMediaSize();
        boolean roll = media != null && media.getId().startsWith("roll");
        int copies = Math.max(1, job.getInfo().getCopies());
        if (pdf == null || !job.start()) {
            job.cancel();
            return;
        }
        PrintQueue.print(this, () -> {
            File f = Content.copy(this, new ParcelFileDescriptor.AutoCloseInputStream(pdf));
            try {
                Prefs prefs = new Prefs(this);
                Sink.Printer sink = new Sink.Printer(prefs);
                // Landscape in the print dialog gives pages that are wider than high. A4, Letter
                // and Legal keep their proportions; the unused rest of a roll length is left out.
                Pdf.render(f, sink, prefs.imageStyle(), Prefs.AUTO, roll ? Prefs.PAGE_CONTENT : Prefs.PAGE_OWN);
                sink.end(prefs);
                if (prefs.cut()) sink.cut();
                return sink.out.bytes();
            } finally {
                f.delete();
            }
        }, copies, error -> {
            if (!job.isStarted()) return;
            if (error == null) job.complete();
            else job.fail(error);
        });
    }

    @Override
    protected void onRequestCancelPrintJob(PrintJob job) {
        job.cancel();
    }
}
