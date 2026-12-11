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

import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.program.Program;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import bfswt.Detector;
import bfswt.Ui;
import loci.plugins.in.ImporterOptions;

/**
 * The Bio-Formats import options in SWT: the same options and groups as the Bio-Formats
 * importer dialog, with the Bio-Formats description of an option shown below when the mouse
 * is over it or it has the focus.
 */
final class MainDialog {

	private final ImporterOptions o;
	private final Map<String, Button> checks = new LinkedHashMap<>();
	private final Map<String, Combo> combos = new LinkedHashMap<>();
	private Text info;
	private boolean ok;

	private MainDialog(ImporterOptions o) {

		this.o = o;
	}

	/** Shows the dialog; returns true (and stores the values in the options) on OK. */
	static boolean show(ImporterOptions o) {

		MainDialog d = new MainDialog(o);
		Ui.sync(d::open);
		return d.ok;
	}

	private void open() {

		Shell shell = new Shell(Ui.parent(), SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL | SWT.RESIZE);
		shell.setText("Bio-Formats Import Options");
		GridLayout gl = new GridLayout(2, true);
		gl.marginWidth = 12;
		gl.marginHeight = 12;
		gl.horizontalSpacing = 12;
		shell.setLayout(gl);
		Label file = new Label(shell, SWT.NONE);
		String name = o.getId();
		int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
		file.setText("File: " + (slash >= 0 && !name.startsWith("http") ? name.substring(slash + 1) : name));
		file.setToolTipText(o.getId());
		GridData fgd = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
		fgd.widthHint = 600;
		file.setLayoutData(fgd);
		Composite left = column(shell), right = column(shell);
		Group g = group(left, "Stack viewing");
		String view = o.getStackFormat();
		combo(g, ImporterOptions.KEY_STACK_FORMAT, Importer.VIEWS, Importer.isSupportedView(view) ? view : ImporterOptions.VIEW_HYPERSTACK);
		combo(g, ImporterOptions.KEY_STACK_ORDER, o.getStackOrders(), o.getStackOrder());
		g = group(left, "Dataset organization");
		check(g, ImporterOptions.KEY_GROUP_FILES);
		check(g, ImporterOptions.KEY_UNGROUP_FILES);
		check(g, ImporterOptions.KEY_SWAP_DIMS);
		check(g, ImporterOptions.KEY_OPEN_ALL_SERIES);
		check(g, ImporterOptions.KEY_CONCATENATE);
		check(g, ImporterOptions.KEY_STITCH_TILES);
		g = group(left, "Color options");
		combo(g, ImporterOptions.KEY_COLOR_MODE, o.getColorModes(), o.getColorMode());
		check(g, ImporterOptions.KEY_AUTOSCALE);
		g = group(right, "Memory management");
		check(g, ImporterOptions.KEY_VIRTUAL);
		check(g, ImporterOptions.KEY_SPECIFY_RANGES);
		check(g, ImporterOptions.KEY_CROP);
		g = group(right, "Split into separate windows");
		check(g, ImporterOptions.KEY_SPLIT_C);
		check(g, ImporterOptions.KEY_SPLIT_Z);
		check(g, ImporterOptions.KEY_SPLIT_T);
		g = group(right, "Metadata viewing");
		check(g, ImporterOptions.KEY_SHOW_METADATA);
		check(g, ImporterOptions.KEY_SHOW_OME_XML);
		check(g, ImporterOptions.KEY_SHOW_ROIS);
		combo(g, ImporterOptions.KEY_ROIS_MODE, o.getROIsModes(), o.getROIsMode());
		Label il = new Label(shell, SWT.NONE);
		il.setText("Information");
		il.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		info = new Text(shell, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.READ_ONLY | SWT.V_SCROLL);
		GridData igd = new GridData(SWT.FILL, SWT.FILL, true, true, 2, 1);
		igd.heightHint = 150;
		igd.widthHint = 600;
		info.setLayoutData(igd);
		info.setText("Move the mouse over an option to see its description.");
		Composite buttons = new Composite(shell, SWT.NONE);
		buttons.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		buttons.setLayout(new GridLayout(4, false));
		Button help = new Button(buttons, SWT.PUSH);
		help.setText("Help");
		help.addListener(SWT.Selection, e -> Program.launch(Detector.DOCS_URL));
		Label space = new Label(buttons, SWT.NONE);
		space.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		Button cancel = new Button(buttons, SWT.PUSH);
		cancel.setText("Cancel");
		Button okb = new Button(buttons, SWT.PUSH);
		okb.setText("OK");
		GridData bgd = new GridData();
		bgd.widthHint = 90;
		okb.setLayoutData(bgd);
		cancel.addListener(SWT.Selection, e -> shell.close());
		okb.addListener(SWT.Selection, e -> {
			apply();
			ok = true;
			shell.close();
		});
		shell.setDefaultButton(okb);
		for(Button b : checks.values())
			b.addListener(SWT.Selection, e -> updateEnabled());
		for(Combo c : combos.values())
			c.addListener(SWT.Selection, e -> updateEnabled());
		updateEnabled();
		shell.pack();
		Dialog.fitToScreen(shell);
		Ui.runModal(shell);
	}

	private Composite column(Shell shell) {

		Composite c = new Composite(shell, SWT.NONE);
		c.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		GridLayout gl = new GridLayout(1, false);
		gl.marginWidth = 0;
		gl.marginHeight = 0;
		c.setLayout(gl);
		return c;
	}

	private Group group(Composite parent, String title) {

		Group g = new Group(parent, SWT.NONE);
		g.setText(title);
		g.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, false));
		g.setLayout(new GridLayout(2, false));
		return g;
	}

	/** The label of an option without the macro marker '_' and the trailing ':'. */
	private String label(String key) {

		String l = o.getLabel(key);
		if(key.equals(ImporterOptions.KEY_UNGROUP_FILES))
			l = "Open files individually";
		l = l.replace('_', ' ').trim();
		return l.endsWith(":") ? l.substring(0, l.length() - 1) : l;
	}

	private void check(Group g, String key) {

		Button b = new Button(g, SWT.CHECK);
		b.setText(label(key));
		b.setSelection(o.isSet(key));
		b.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		describe(b, key);
		checks.put(key, b);
	}

	private void combo(Group g, String key, String[] items, String value) {

		Label l = new Label(g, SWT.NONE);
		l.setText(label(key) + ":");
		Combo c = new Combo(g, SWT.READ_ONLY | SWT.DROP_DOWN);
		c.setItems(items);
		int i = java.util.Arrays.asList(items).indexOf(value);
		c.select(Math.max(0, i));
		c.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		describe(l, key);
		describe(c, key);
		combos.put(key, c);
	}

	private void describe(Control c, String key) {

		String text = Ui.plain(o.getInfo(key));
		if(key.equals(ImporterOptions.KEY_STACK_FORMAT))
			text += "\n\nIn SWTImageJ: Hyperstack, Standard ImageJ and Metadata only (the Data Browser of the Bio-Formats plugin is an AWT window).";
		String t = text;
		c.addListener(SWT.MouseEnter, e -> info.setText(t));
		c.addListener(SWT.FocusIn, e -> info.setText(t));
	}

	private boolean sel(String key) {

		Button b = checks.get(key);
		return b != null && b.getSelection();
	}

	private String value(String key) {

		Combo c = combos.get(key);
		return c != null ? c.getText() : null;
	}

	/** Options that depend on others (as in the Bio-Formats importer). */
	private void updateEnabled() {

		String view = value(ImporterOptions.KEY_STACK_FORMAT);
		boolean none = ImporterOptions.VIEW_NONE.equals(view);
		/* A hyperstack has the order XYCZT; the order can be chosen for a standard stack */
		combos.get(ImporterOptions.KEY_STACK_ORDER).setEnabled(ImporterOptions.VIEW_STANDARD.equals(view));
		checks.get(ImporterOptions.KEY_GROUP_FILES).setEnabled(!sel(ImporterOptions.KEY_UNGROUP_FILES));
		checks.get(ImporterOptions.KEY_UNGROUP_FILES).setEnabled(!sel(ImporterOptions.KEY_GROUP_FILES));
		combos.get(ImporterOptions.KEY_ROIS_MODE).setEnabled(sel(ImporterOptions.KEY_SHOW_ROIS) && !none);
		checks.get(ImporterOptions.KEY_SHOW_ROIS).setEnabled(!none);
		String[] pixelKeys = {ImporterOptions.KEY_VIRTUAL, ImporterOptions.KEY_SPECIFY_RANGES, ImporterOptions.KEY_CROP, ImporterOptions.KEY_SPLIT_C, ImporterOptions.KEY_SPLIT_Z, ImporterOptions.KEY_SPLIT_T, ImporterOptions.KEY_AUTOSCALE, ImporterOptions.KEY_CONCATENATE, ImporterOptions.KEY_STITCH_TILES};
		for(String k : pixelKeys)
			checks.get(k).setEnabled(!none);
		combos.get(ImporterOptions.KEY_COLOR_MODE).setEnabled(!none);
	}

	private void apply() {

		for(Map.Entry<String, Button> e : checks.entrySet())
			o.setValue(e.getKey(), e.getValue().getSelection());
		for(Map.Entry<String, Combo> e : combos.entrySet())
			o.setValue(e.getKey(), e.getValue().getText());
		if(o.isGroupFiles() && o.isUngroupFiles())
			o.setUngroupFiles(false);
	}
}
