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

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

/** Asks for one line of text (call in the UI thread). */
final class InputDialog {

	private final String title, message, initial;

	InputDialog(Shell parent, String title, String message, String initial) {

		this.title = title;
		this.message = message;
		this.initial = initial;
	}

	String open() {

		String[] r = {null};
		Text[] t = {null};
		boolean ok = Dialog.show(title, message, c -> {
			c.setLayout(new GridLayout(1, false));
			t[0] = new Text(c, SWT.BORDER | SWT.SINGLE);
			GridData gd = new GridData(SWT.FILL, SWT.CENTER, true, false);
			gd.widthHint = 460;
			t[0].setLayoutData(gd);
			t[0].setText(initial != null ? initial : "");
			t[0].setSelection(t[0].getText().length());
		}, () -> {
			r[0] = t[0].getText();
			return true;
		});
		return ok ? r[0] : null;
	}
}
