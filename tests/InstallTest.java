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
package bfswt;

import java.io.File;
import ij.IJ;
import ij.ImageJ;

/** Installs a Bio-Formats jar into an empty plugins folder and runs a macro import afterwards. */
public class InstallTest {
	public static void main(String[] a) throws Exception {
		IJ.getInstance();
		Thread t = new Thread(() -> {
			try {
				while (IJ.getInstance() == null) Thread.sleep(200);
				Thread.sleep(2000);
				System.out.println("before: available " + Detector.isAvailable());
				try { NotFoundDialog.installJar(new File(a[1])); } catch (Exception e) { System.out.println("wrong jar rejected: " + e.getMessage().split("\n")[0]); }
				File dst = NotFoundDialog.installJar(new File(a[0]));
				System.out.println("installed " + dst.getName() + " in " + dst.getParentFile().getName() + "; available " + Detector.isAvailable() + "; version " + Detector.getVersion());
				ij.Menus.updateImageJMenus();
				IJ.run("Bio-Formats (SWT)...", "open=[" + a[2] + "] color_mode=Composite view=Hyperstack");
				System.out.println("menus: Bio-Formats Importer=" + ij.Menus.getCommands().containsKey("Bio-Formats Importer") + " Bio-Formats (SWT)...=" + ij.Menus.getCommands().containsKey("Bio-Formats (SWT)..."));
				System.out.println("images after install " + ij.WindowManager.getImageCount());
			} catch (Throwable e) { e.printStackTrace(); }
			System.exit(0);
		});
		t.setDaemon(true);
		t.start();
		ImageJ.main(new String[0]);
	}
}
