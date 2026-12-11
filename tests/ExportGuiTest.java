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
import org.eclipse.swt.widgets.Shell;
public class ExportGuiTest {
	public static void main(String[] a) throws Exception {
		IJ.getInstance();
		Thread t = new Thread(() -> {
			try {
				while (IJ.getInstance() == null) Thread.sleep(200);
				Thread.sleep(1500);
				ImagePlus imp = IJ.createHyperStack("cells", 400, 300, 3, 6, 4, 16);
				imp.show();
				Thread.sleep(800);
				Thread w = new Thread(() -> {
					try {
						Shell s = GuiTest.waitShellStatic(x -> x.getText().equals("Bio-Formats Exporter (SWT)"));
						Thread.sleep(800);
						GuiTest.shotStatic(s, "11_export_options");
						GuiTest.pushStatic(s, "OK");
					} catch (Throwable e) { e.printStackTrace(); }
				});
				w.setDaemon(true); w.start();
				ExportUI.Options o = new ExportUI.Options();
				o.path = a[0];
				System.out.println("ok " + ExportUI.optionsDialog(imp, o) + " compression " + o.compression + " roi " + o.saveRoi);
			} catch (Throwable e) { e.printStackTrace(); }
			System.exit(0);
		});
		t.setDaemon(true); t.start();
		ImageJ.main(new String[0]);
	}
}
