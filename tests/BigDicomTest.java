/*******************************************************************************
 * Copyright (c) 2026 M. Austenfeld
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     M. Austenfeld
 *******************************************************************************/
package bfswt.impl;

import java.io.File;
import ij.*;

/** Large uncalibrated and calibrated images as DICOM (the tiled mode of the DICOM writer). */
public class BigDicomTest {
	public static void main(String[] a) throws Exception {
		IJ.getInstance();
		Thread t = new Thread(() -> {
			try {
				while (IJ.getInstance() == null) Thread.sleep(200);
				Thread.sleep(1500);
				ExportUI.quiet = true;
				if (a.length > 1) {
					ImagePlus imp = IJ.openImage(a[1]); if (System.getProperty("stack") != null) { imp = new ImagePlus(imp.getTitle(), imp.getStack()); imp.setDimensions(1, imp.getStackSize(), 1); } if (System.getProperty("show") != null) { imp.show(); Thread.sleep(3000); }
					System.out.println("RESULT opened " + imp + " cal " + imp.getCalibration() + " composite " + imp.isComposite());
					ExportUI.Options o = new ExportUI.Options();
					o.path = new File(a[0], a.length > 2 ? a[2] : "user.dcm").getPath();
					o.saveRoi = System.getProperty("roi") != null;
					o.compression = System.getProperty("comp");
					System.out.println("RESULT options roi " + o.saveRoi + " compression " + o.compression + " types " + java.util.Arrays.toString(ExportUI.writer(o.path).getCompressionTypes()));
					ExportUI.forceSplitForSinglePlaneFormats(imp, o);
					ExportUI.export(imp, o);
					Throwable e = ExportUI.lastError;
					if (e != null) { System.out.println("RESULT user: ERROR " + e); for (StackTraceElement st : e.getStackTrace()) if (st.getClassName().startsWith("loci") || st.getClassName().startsWith("bfswt")) System.out.println("RESULT    at " + st); }
					else System.out.println("RESULT user: OK " + new File(o.path).length());
					System.exit(0);
				}
				String[][] cases = { {"big_uncal", ""}, {"big_pixelunit", "pixel"}, {"big_um", "micron"} };
				for (String[] c : cases) {
					ImagePlus imp = IJ.createHyperStack(c[0], 3000, 2500, 3, 1, 1, 16);
					imp.getProcessor().setColor(1000); imp.getProcessor().fill();
					if (c[1].equals("micron")) { imp.getCalibration().pixelWidth = imp.getCalibration().pixelHeight = 0.5; imp.getCalibration().setUnit("micron"); }
					if (c[1].equals("pixel")) { imp.getCalibration().pixelWidth = 2; imp.getCalibration().setUnit("pixel"); }
					ExportUI.Options o = new ExportUI.Options();
					o.path = new File(a[0], c[0] + ".dcm").getPath();
					ExportUI.forceSplitForSinglePlaneFormats(imp, o);
					ExportUI.export(imp, o);
					Throwable e = ExportUI.lastError;
					File f = new File(o.path);
					System.out.println("RESULT " + c[0] + ": " + (e == null ? "OK " + f.length() + " bytes" : "ERROR " + e + " (partial file left: " + f.exists() + ")"));
				}
			} catch (Throwable e) { e.printStackTrace(System.out); }
			System.exit(0);
		});
		t.setDaemon(true); t.start();
		ImageJ.main(new String[0]);
	}
}
