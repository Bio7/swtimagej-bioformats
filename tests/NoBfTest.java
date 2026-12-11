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

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.*;
import ij.IJ;
import ij.ImageJ;

/** Runs the importer without Bio-Formats: the "not found" dialog must appear. */
public class NoBfTest {
	public static void main(String[] a) throws Exception {
		IJ.getInstance();
		Thread t = new Thread(() -> {
			try {
				while (IJ.getInstance() == null) Thread.sleep(200);
				Thread.sleep(2000);
				System.out.println("available " + Detector.isAvailable());
				Thread w = new Thread(() -> {
					try {
						Shell s = bfswt.impl.GuiTest.waitShellStatic(x -> x.getText().equals("Bio-Formats (SWT)"));
						Thread.sleep(800);
						bfswt.impl.GuiTest.shotStatic(s, "0_notfound");
						bfswt.impl.GuiTest.pushStatic(s, "Close");
					} catch (Throwable e) { e.printStackTrace(); }
				});
				w.setDaemon(true);
				w.start();
				new BioFormatsSWT().run("importer");
				System.out.println("returned without Bio-Formats");
			} catch (Throwable e) { e.printStackTrace(); }
			System.exit(0);
		});
		t.setDaemon(true);
		t.start();
		ImageJ.main(new String[0]);
	}
}
