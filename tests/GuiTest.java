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
import java.util.function.Predicate;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.widgets.*;

import ij.IJ;
import ij.ImageJ;
import ij.ImagePlus;
import ij.WindowManager;
import loci.plugins.in.ImporterOptions;

/** Drives the SWT dialogs of the importer like a user and saves a picture of each window. */
public class GuiTest {

	static String shots;
	static Display d;

	public static void main(String[] a) throws Exception {
		String id = a[0];
		shots = a[1];
		IJ.getInstance();
		Thread t = new Thread(() -> {
			try {
				while (IJ.getInstance() == null) Thread.sleep(200);
				Thread.sleep(2500);
				d = Display.getDefault();
				run(id);
			} catch (Throwable e) {
				e.printStackTrace();
			}
			System.out.println("GUITEST DONE");
			System.exit(0);
		});
		t.setDaemon(true);
		t.start();
		ImageJ.main(new String[0]);
	}

	static void run(String id) throws Exception {
		loci.common.DebugTools.setRootLevel("WARN");
		ImporterOptions o = new ImporterOptions();
		o.setId(id);
		/* the main dialog: options as a user would click them */
		Thread ui = new Thread(() -> {
			try {
				Shell s = waitShell(x -> x.getText().equals("Bio-Formats Import Options"));
				Thread.sleep(800);
				hover(s, "Autoscale");
				shot(s, "1_main");
				check(s, "Swap dimensions", true);
				check(s, "Specify range for each series", true);
				check(s, "Crop on import", true);
				check(s, "Display metadata", true);
				check(s, "Display OME-XML metadata", true);
				combo(s, "Custom");
				shot(s, "1b_main_set");
				push(s, "OK");
				s = waitShell(x -> x.getText().equals("Bio-Formats Series Options"));
				Thread.sleep(3000);
				shot(s, "2_series");
				checkIndex(s, 0, false);
				checkIndex(s, 1, true);
				checkIndex(s, 2, true);
				push(s, "OK");
				s = waitShell(x -> x.getText().startsWith("Bio-Formats Dimension"));
				Thread.sleep(600);
				/* series 2: the 6 planes stored as Z are time points, the 4 stored as T are Z */
				comboIndex(s, 0, "T");
				comboIndex(s, 2, "Z");
				shot(s, "3_swap");
				push(s, "OK");
				s = waitShell(x -> x.getText().startsWith("Bio-Formats Range"));
				Thread.sleep(600);
				spinner(s, 0, 2); // series 2: channels from 2
				shot(s, "4_range");
				push(s, "OK");
				s = waitShell(x -> x.getText().startsWith("Bio-Formats Crop"));
				Thread.sleep(600);
				spinner(s, 2, 250); // series 2 width
				spinner(s, 3, 150); // height
				shot(s, "5_crop");
				push(s, "OK");
				s = waitShell(x -> x.getText().startsWith("Bio-Formats Custom"));
				Thread.sleep(600);
				shot(s, "6_colors");
				push(s, "OK");
				s = waitShell(x -> x.getText().startsWith("Original Metadata"));
				Thread.sleep(800);
				shot(s, "7_metadata");
				s = waitShell(x -> x.getText().startsWith("OME Metadata"));
				Thread.sleep(800);
				shot(s, "8_omexml");
			} catch (Throwable e) {
				e.printStackTrace();
			}
		});
		ui.setDaemon(true);
		ui.start();
		if (!MainDialog.show(o)) { System.out.println("main canceled"); return; }
		ImagePlus[] imps = Importer.importData(o, true, null);
		ui.join(20000);
		Thread.sleep(1500);
		for (ImagePlus imp : imps)
			System.out.println("IMAGE " + imp.getTitle().replaceAll(".*fake - ", "") + " " + imp.getWidth() + "x" + imp.getHeight() + " c" + imp.getNChannels() + " z" + imp.getNSlices() + " t" + imp.getNFrames() + " " + (imp.isComposite() ? "mode " + ((ij.CompositeImage)imp).getMode() + " lut1 " + ((ij.CompositeImage)imp).getChannelLut(1) : ""));
		ImagePlus cur = WindowManager.getCurrentImage();
		if (cur != null) {
			Shell[] s = { null };
			d.syncExec(() -> s[0] = cur.getWindow() != null ? cur.getWindow().getShell() : null);
			if (s[0] != null) shot(s[0], "9_image");
		}
		System.out.println("OPTIONS " + Importer.macroOptions(o, null));
	}

	public static Shell waitShellStatic(Predicate<Shell> p) throws InterruptedException { d = Display.getDefault(); return waitShell(p); }
	public static void shotStatic(Shell s, String name) { d = Display.getDefault(); if (shots == null) shots = System.getProperty("shots"); shot(s, name); }
	public static void pushStatic(Shell s, String text) { d = Display.getDefault(); push(s, text); }

	/* ---------- helpers (UI thread) ---------- */

	static Shell waitShell(Predicate<Shell> p) throws InterruptedException {
		for (int i = 0; i < 300; i++) {
			Shell[] r = { null };
			d.syncExec(() -> {
				for (Shell s : d.getShells())
					if (!s.isDisposed() && s.isVisible() && p.test(s)) r[0] = s;
			});
			if (r[0] != null) return r[0];
			Thread.sleep(100);
		}
		throw new IllegalStateException("shell not found");
	}

	static <T extends Control> T find(Composite c, Class<T> type, Predicate<T> p) {
		for (Control ch : c.getChildren()) {
			if (type.isInstance(ch) && p.test(type.cast(ch))) return type.cast(ch);
			if (ch instanceof Composite) {
				T r = find((Composite) ch, type, p);
				if (r != null) return r;
			}
		}
		return null;
	}

	static java.util.List<Control> all(Composite c, Class<?> type, java.util.List<Control> l) {
		for (Control ch : c.getChildren()) {
			if (type.isInstance(ch)) l.add(ch);
			if (ch instanceof Composite) all((Composite) ch, type, l);
		}
		return l;
	}

	static void check(Shell s, String text, boolean on) {
		d.syncExec(() -> {
			Button b = find(s, Button.class, x -> text.equals(x.getText()));
			b.setSelection(on);
			b.notifyListeners(SWT.Selection, new Event());
		});
	}

	static void checkIndex(Shell s, int i, boolean on) {
		d.syncExec(() -> {
			java.util.List<Control> l = all(s, Button.class, new java.util.ArrayList<>());
			l.removeIf(x -> (x.getStyle() & SWT.CHECK) == 0);
			Button b = (Button) l.get(i);
			b.setSelection(on);
		});
	}

	static void push(Shell s, String text) {
		d.asyncExec(() -> {
			Button b = find(s, Button.class, x -> text.equals(x.getText()));
			b.notifyListeners(SWT.Selection, new Event());
		});
	}

	static void hover(Shell s, String text) {
		d.syncExec(() -> {
			Button b = find(s, Button.class, x -> text.equals(x.getText()));
			b.notifyListeners(SWT.MouseEnter, new Event());
		});
	}

	static void combo(Shell s, String item) {
		d.syncExec(() -> {
			for (Control c : all(s, Combo.class, new java.util.ArrayList<>())) {
				Combo cb = (Combo) c;
				int i = java.util.Arrays.asList(cb.getItems()).indexOf(item);
				if (i >= 0) { cb.select(i); cb.notifyListeners(SWT.Selection, new Event()); }
			}
		});
	}

	static void comboIndex(Shell s, int index, String item) {
		d.syncExec(() -> {
			Combo cb = (Combo) all(s, Combo.class, new java.util.ArrayList<>()).get(index);
			cb.select(java.util.Arrays.asList(cb.getItems()).indexOf(item));
		});
	}

	static void spinner(Shell s, int index, int v) {
		d.syncExec(() -> ((Spinner) all(s, Spinner.class, new java.util.ArrayList<>()).get(index)).setSelection(v));
	}

	/** The window as on screen (title bar included) via screencapture, else Control.print. */
	static void shot(Shell s, String name) {
		long[] num = { -1 };
		d.syncExec(() -> {
			s.forceActive();
			try {
				java.lang.reflect.Field f = Shell.class.getDeclaredField("window");
				f.setAccessible(true);
				Object win = f.get(s);
				num[0] = (long) win.getClass().getMethod("windowNumber").invoke(win);
			} catch (Throwable e) {
			}
		});
		try { Thread.sleep(400); } catch (InterruptedException e) { }
		File f = new File(shots, name + ".png");
		try {
			if (num[0] > 0) {
				new ProcessBuilder("screencapture", "-o", "-x", "-l" + num[0], f.getPath()).start().waitFor();
				if (f.length() > 0) { System.out.println("SHOT " + name + " (window " + num[0] + ")"); return; }
			}
		} catch (Exception e) {
		}
		d.syncExec(() -> {
			org.eclipse.swt.graphics.Point p = s.getSize();
			Image img = new Image(d, p.x, p.y);
			GC gc = new GC(img);
			s.print(gc);
			gc.dispose();
			ImageLoader l = new ImageLoader();
			l.data = new org.eclipse.swt.graphics.ImageData[] { img.getImageData() };
			l.save(f.getPath(), SWT.IMAGE_PNG);
			img.dispose();
		});
		System.out.println("SHOT " + name + " (print)");
	}
}
