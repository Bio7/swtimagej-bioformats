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
import ij.*;
import java.io.File;
/** Exports several image types to the given formats and prints errors with their cause. */
public class FormatMatrix {
	public static void main(String[] a) throws Exception {
		IJ.getInstance();
		Thread t = new Thread(() -> {
			try {
				while (IJ.getInstance() == null) Thread.sleep(200);
				Thread.sleep(1500);
				ExportUI.quiet = true;
				for (String ext : a[1].split(",")) {
					ImagePlus[] imps = {
						IJ.createImage("b8", "8-bit ramp", 64, 48, 1),
						IJ.createImage("s16", "16-bit ramp", 64, 48, 1),
						IJ.createImage("f32", "32-bit ramp", 64, 48, 1),
						IJ.createImage("rgb", "RGB ramp", 64, 48, 1),
						IJ.createImage("stack16", "16-bit ramp", 64, 48, 5),
						IJ.createHyperStack("hyper16", 64, 48, 3, 4, 2, 16),
					};
					for (ImagePlus imp : imps) {
						imp.show();
						ExportUI.Options o = new ExportUI.Options();
						o.path = new File(a[0], imp.getTitle() + "." + ext).getPath();
						ExportUI.forceSplitForSinglePlaneFormats(imp, o);
						String chk = ExportUI.checkPixelType(imp, o.path);
						if (chk != null) { System.out.println(ext + " " + imp.getTitle() + ": CHECK " + chk.split("\n")[0]); imp.changes = false; imp.close(); continue; }
						ExportUI.export(imp, o);
						Throwable e = ExportUI.lastError;
						if (e == null) {
							File f = new File(o.path);
							System.out.println(ext + " " + imp.getTitle() + ": OK " + (f.exists() ? f.length() + " bytes" : "(split)"));
						} else {
							System.out.println(ext + " " + imp.getTitle() + ": ERROR " + e);
							Throwable c = e; int d = 0;
							while (c.getCause() != null && d++ < 5) { c = c.getCause(); System.out.println("    caused by " + c); }
							int n = 0;
							for (StackTraceElement st : e.getStackTrace()) if ((st.getClassName().startsWith("loci") || st.getClassName().startsWith("bfswt")) && n++ < 6) System.out.println("    at " + st);
						}
						imp.changes = false; imp.close();
					}
				}
			} catch (Throwable e) { e.printStackTrace(System.out); }
			System.exit(0);
		});
		t.setDaemon(true); t.start();
		ImageJ.main(new String[0]);
	}
}
