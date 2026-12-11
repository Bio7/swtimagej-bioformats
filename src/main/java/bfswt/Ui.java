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

import java.util.function.Supplier;

import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;

/** Small SWT helpers: UI-thread calls and modal dialogs from the plugin thread. */
public final class Ui {

	private Ui() {
	}

	public static Display display() {

		return Display.getDefault();
	}

	/** Runs the supplier in the UI thread and returns its result. */
	@SuppressWarnings("unchecked")
	public static <T> T sync(Supplier<T> s) {

		Display d = display();
		if(d.getThread() == Thread.currentThread())
			return s.get();
		Object[] r = new Object[1];
		RuntimeException[] ex = new RuntimeException[1];
		d.syncExec(() -> {
			try {
				r[0] = s.get();
			} catch(RuntimeException e) {
				ex[0] = e;
			}
		});
		if(ex[0] != null)
			throw ex[0];
		return (T)r[0];
	}

	public static void sync(Runnable r) {

		sync(() -> {
			r.run();
			return null;
		});
	}

	public static void async(Runnable r) {

		Display d = display();
		if(!d.isDisposed())
			d.asyncExec(r);
	}

	/** Opens the shell and runs the event loop until it is closed (call in the UI thread). */
	public static void runModal(Shell shell) {

		shell.open();
		Display d = shell.getDisplay();
		while(!shell.isDisposed())
			if(!d.readAndDispatch())
				d.sleep();
	}

	/** The active shell as parent of a dialog, or null. */
	public static Shell parent() {

		Shell s = display().getActiveShell();
		return s != null && !s.isDisposed() ? s : null;
	}

	/** A larger bold font for a title label (disposed with the label). */
	public static void titleFont(org.eclipse.swt.widgets.Control c) {

		org.eclipse.swt.graphics.FontData[] fd = c.getFont().getFontData();
		for(org.eclipse.swt.graphics.FontData f : fd) {
			f.setStyle(org.eclipse.swt.SWT.BOLD);
			f.setHeight(f.getHeight() + 3);
		}
		org.eclipse.swt.graphics.Font font = new org.eclipse.swt.graphics.Font(c.getDisplay(), fd);
		c.setFont(font);
		c.addListener(org.eclipse.swt.SWT.Dispose, e -> font.dispose());
	}

	/** Plain text from the HTML help texts of the Bio-Formats options. */
	public static String plain(String html) {

		if(html == null)
			return "";
		String s = html.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("(?i)<li>", "\n  • ").replaceAll("(?i)</?ul>", "\n");
		s = s.replaceAll("<[^>]+>", "").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"");
		s = s.replaceAll("[ \\t]+", " ").replaceAll(" *\n *", "\n").replaceAll("\n{3,}", "\n\n");
		return s.trim();
	}
}
