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

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;

import bfswt.Ui;

/** A modal dialog with a message, content and OK/Cancel (call from any thread). */
final class Dialog {

	private Dialog() {
	}

	/**
	 * Shows the dialog. content builds the controls; onOk validates and applies the values
	 * (return false to keep the dialog open). Returns true if OK was pressed.
	 */
	static boolean show(String title, String message, Consumer<Composite> content, BooleanSupplier onOk) {

		return Ui.sync(() -> {
			boolean[] ok = {false};
			Shell shell = new Shell(Ui.parent(), SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL | SWT.RESIZE);
			shell.setText(title);
			GridLayout gl = new GridLayout(1, false);
			gl.marginWidth = 12;
			gl.marginHeight = 12;
			gl.verticalSpacing = 10;
			shell.setLayout(gl);
			if(message != null) {
				Label l = new Label(shell, SWT.WRAP);
				l.setText(message);
				GridData gd = new GridData(SWT.FILL, SWT.TOP, true, false);
				gd.widthHint = 460;
				l.setLayoutData(gd);
			}
			Composite c = new Composite(shell, SWT.NONE);
			c.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
			content.accept(c);
			Composite buttons = new Composite(shell, SWT.NONE);
			buttons.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false));
			buttons.setLayout(new GridLayout(2, true));
			Button cancel = new Button(buttons, SWT.PUSH);
			cancel.setText("Cancel");
			cancel.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
			Button okButton = new Button(buttons, SWT.PUSH);
			okButton.setText("OK");
			GridData gd = new GridData(SWT.FILL, SWT.CENTER, true, false);
			gd.widthHint = 90;
			okButton.setLayoutData(gd);
			cancel.addListener(SWT.Selection, e -> shell.close());
			okButton.addListener(SWT.Selection, e -> {
				if(onOk == null || onOk.getAsBoolean()) {
					ok[0] = true;
					shell.close();
				}
			});
			shell.setDefaultButton(okButton);
			shell.pack();
			fitToScreen(shell);
			Ui.runModal(shell);
			return ok[0];
		});
	}

	/** Keeps the shell inside the monitor and centres it. */
	static void fitToScreen(Shell shell) {

		org.eclipse.swt.graphics.Rectangle m = (shell.getParent() != null ? shell.getParent().getMonitor() : shell.getDisplay().getPrimaryMonitor()).getClientArea();
		org.eclipse.swt.graphics.Point s = shell.getSize();
		int w = Math.min(s.x, m.width - 40), h = Math.min(s.y, m.height - 60);
		shell.setSize(w, h);
		shell.setLocation(m.x + (m.width - w) / 2, m.y + Math.max(20, (m.height - h) / 3));
	}
}
