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
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.program.Program;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;

import ij.IJ;

/**
 * Shown when Bio-Formats is not installed. Bio-Formats is licensed under the GPL and is
 * therefore not shipped with this plugin: the user downloads it and installs the jar
 * (copied into <plugins>/jars).
 */
final class NotFoundDialog {

	private NotFoundDialog() {
	}

	/** Returns true if a Bio-Formats jar was installed (the class loader is reset). */
	static boolean show() {

		return Ui.sync(() -> {
			boolean[] installed = {false};
			Shell shell = new Shell(Ui.parent(), SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL | SWT.RESIZE);
			shell.setText("Bio-Formats (SWT)");
			shell.setLayout(new GridLayout(1, false));
			Label title = new Label(shell, SWT.NONE);
			title.setText("Bio-Formats was not found");
			Ui.titleFont(title);
			File jars = Detector.getJarsFolder();
			Link text = new Link(shell, SWT.WRAP);
			text.setText("This importer is a user interface for the Bio-Formats library, which reads more than 160 "
					+ "file formats of microscopy and other imaging devices.\n\n"
					+ "Bio-Formats is licensed under the GNU General Public License (GPL) and is not included in this plugin. "
					+ "To use the importer:\n\n"
					+ "  1. Download \"" + Detector.JAR_NAME + "\" from <a href=\"" + Detector.DOWNLOAD_URL + "\">" + Detector.DOWNLOAD_URL + "</a>\n"
					+ "  2. Press \"Install Downloaded Jar...\" and select the file, or copy it into the folder\n"
					+ "      " + (jars != null ? jars.getPath() : "plugins/jars") + "\n\n"
					+ "By installing Bio-Formats you accept its license (GPL).");
			GridData gd = new GridData(SWT.FILL, SWT.FILL, true, true);
			gd.widthHint = 560;
			text.setLayoutData(gd);
			text.addListener(SWT.Selection, e -> Program.launch(e.text));
			Composite buttons = new Composite(shell, SWT.NONE);
			buttons.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false));
			buttons.setLayout(new GridLayout(3, false));
			Button download = new Button(buttons, SWT.PUSH);
			download.setText("Open Download Page");
			download.addListener(SWT.Selection, e -> Program.launch(Detector.DOWNLOAD_URL));
			Button install = new Button(buttons, SWT.PUSH);
			install.setText("Install Downloaded Jar...");
			install.addListener(SWT.Selection, e -> {
				if(install(shell)) {
					installed[0] = true;
					shell.close();
				}
			});
			Button close = new Button(buttons, SWT.PUSH);
			close.setText("Close");
			close.addListener(SWT.Selection, e -> shell.close());
			shell.setDefaultButton(download);
			shell.pack();
			Ui.runModal(shell);
			return installed[0];
		});
	}

	/** Copies a user-selected Bio-Formats jar into <plugins>/jars. */
	private static boolean install(Shell shell) {

		FileDialog fd = new FileDialog(shell, SWT.OPEN);
		fd.setText("Select " + Detector.JAR_NAME);
		fd.setFilterExtensions(new String[]{"*.jar", "*.*"});
		String path = fd.open();
		if(path == null)
			return false;
		try {
			File dst = installJar(new File(path));
			IJ.log("Bio-Formats (SWT): installed " + dst.getPath() + " (Bio-Formats " + Detector.getVersion() + ")");
			/* Adds the menus of the Bio-Formats plugin (exporter, tools) without a restart */
			ij.Menus.updateImageJMenus();
			return true;
		} catch(Exception ex) {
			message(shell, SWT.ICON_ERROR, ex.getMessage());
			return false;
		}
	}

	/**
	 * Copies a Bio-Formats jar into <plugins>/jars and resets the plugin class loader so that
	 * it is found at once. Returns the installed file; throws with a message for the user.
	 */
	static File installJar(File src) throws Exception {

		if(!Detector.isBioFormatsJar(src))
			throw new Exception("\"" + src.getName() + "\" does not contain the Bio-Formats ImageJ importer.\n\nPlease select \"" + Detector.JAR_NAME + "\".");
		File dir = Detector.getJarsFolder();
		if(dir == null)
			throw new Exception("The ImageJ plugins folder is not known.");
		dir.mkdirs();
		/* The name keeps its "_": ImageJ then also installs the menus of the Bio-Formats plugin (exporter, tools) */
		String name = src.getName();
		File dst = new File(dir, name.indexOf('_') >= 0 && name.startsWith("bioformats") ? name : Detector.JAR_NAME);
		try {
			if(!dst.getCanonicalFile().equals(src.getCanonicalFile()))
				Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
		} catch(Exception e) {
			throw new Exception("Could not copy the jar:\n" + e.getMessage());
		}
		/* A new plugin class loader includes the new jar */
		IJ.resetClassLoader();
		if(!Detector.isAvailable())
			throw new Exception("The jar was copied to\n" + dst.getPath() + "\nbut could not be loaded yet. Please restart ImageJ.");
		return dst;
	}

	static void message(Shell shell, int icon, String msg) {

		MessageBox mb = new MessageBox(shell, icon | SWT.OK);
		mb.setText("Bio-Formats (SWT)");
		mb.setMessage(msg);
		mb.open();
	}
}
