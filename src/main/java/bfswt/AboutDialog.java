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
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.program.Program;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Shell;


/** Shows the found Bio-Formats version and location, and the license note. */
final class AboutDialog {

	private AboutDialog() {
	}

	static void show() {

		Ui.sync(() -> {
			Shell shell = new Shell(Ui.parent(), SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL);
			shell.setText("About Bio-Formats (SWT)");
			shell.setLayout(new GridLayout(1, false));
			Label title = new Label(shell, SWT.NONE);
			title.setText("Bio-Formats (SWT)");
			Ui.titleFont(title);
			Link text = new Link(shell, SWT.WRAP);
			text.setText("An SWT user interface for the Bio-Formats importer in SWTImageJ.\n\n"
					+ "Bio-Formats version:  " + Detector.getVersion() + "\n"
					+ "Loaded from:  " + Detector.getLocation() + "\n\n"
					+ "Bio-Formats is developed by the Open Microscopy Environment and licensed under the GPL; "
					+ "it is installed separately and is not part of this plugin.\n"
					+ "This plugin: Eclipse Public License 2.0.\n"
					+ "Documentation: <a href=\"" + Detector.DOCS_URL + "\">" + Detector.DOCS_URL + "</a>");
			GridData gd = new GridData(SWT.FILL, SWT.FILL, true, true);
			gd.widthHint = 560;
			text.setLayoutData(gd);
			text.addListener(SWT.Selection, e -> Program.launch(e.text));
			Button ok = new Button(shell, SWT.PUSH);
			ok.setText("OK");
			ok.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false));
			ok.addListener(SWT.Selection, e -> shell.close());
			shell.setDefaultButton(ok);
			shell.pack();
			Ui.runModal(shell);
		});
	}
}
