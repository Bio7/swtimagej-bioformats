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

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;

import bfswt.Ui;
import ij.IJ;
import loci.plugins.in.ImportProcess;

/** The original metadata (key/value) in a searchable table, with copy and save. */
final class MetadataWindow {

	private MetadataWindow() {
	}

	static void show(ImportProcess process) {

		Map<String, Object> md = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		try {
			md.putAll(process.getOriginalMetadata());
		} catch(Exception e) {
			IJ.log("Bio-Formats (SWT): no original metadata (" + e + ")");
			return;
		}
		List<String[]> rows = new ArrayList<>();
		for(Map.Entry<String, Object> e : md.entrySet())
			rows.add(new String[]{e.getKey(), String.valueOf(e.getValue())});
		String title = "Original Metadata - " + process.getIdName();
		Ui.sync(() -> open(title, rows));
	}

	private static void open(String title, List<String[]> rows) {

		Shell shell = new Shell(Ui.display(), SWT.SHELL_TRIM);
		shell.setText(title);
		shell.setLayout(new GridLayout(1, false));
		Composite top = new Composite(shell, SWT.NONE);
		top.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		top.setLayout(new GridLayout(5, false));
		Label fl = new Label(top, SWT.NONE);
		fl.setText("Filter:");
		Text filter = new Text(top, SWT.BORDER | SWT.SEARCH | SWT.ICON_CANCEL);
		filter.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		Label count = new Label(top, SWT.NONE);
		Button copy = new Button(top, SWT.PUSH);
		copy.setText("Copy");
		Button save = new Button(top, SWT.PUSH);
		save.setText("Save As...");
		Table table = new Table(shell, SWT.BORDER | SWT.MULTI | SWT.FULL_SELECTION | SWT.VIRTUAL);
		table.setHeaderVisible(true);
		table.setLinesVisible(true);
		table.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		TableColumn ck = new TableColumn(table, SWT.LEFT);
		ck.setText("Key");
		ck.setWidth(460);
		TableColumn cv = new TableColumn(table, SWT.LEFT);
		cv.setText("Value");
		cv.setWidth(320);
		List<String[]> shown = new ArrayList<>(rows);
		table.addListener(SWT.SetData, e -> {
			TableItem item = (TableItem)e.item;
			int i = table.indexOf(item);
			if(i >= 0 && i < shown.size())
				item.setText(shown.get(i));
		});
		Runnable refresh = () -> {
			String f = filter.getText().toLowerCase(Locale.ROOT);
			shown.clear();
			for(String[] r : rows)
				if(f.isEmpty() || r[0].toLowerCase(Locale.ROOT).contains(f) || r[1].toLowerCase(Locale.ROOT).contains(f))
					shown.add(r);
			table.clearAll();
			table.setItemCount(shown.size());
			count.setText(shown.size() + " of " + rows.size());
			top.layout();
		};
		filter.addListener(SWT.Modify, e -> refresh.run());
		copy.addListener(SWT.Selection, e -> {
			int[] sel = table.getSelectionIndices();
			StringBuilder sb = new StringBuilder();
			if(sel.length == 0)
				for(String[] r : shown)
					sb.append(r[0]).append('\t').append(r[1]).append('\n');
			else
				for(int i : sel)
					sb.append(shown.get(i)[0]).append('\t').append(shown.get(i)[1]).append('\n');
			Clipboard cb = new Clipboard(shell.getDisplay());
			cb.setContents(new Object[]{sb.toString()}, new Transfer[]{TextTransfer.getInstance()});
			cb.dispose();
		});
		save.addListener(SWT.Selection, e -> {
			FileDialog fd = new FileDialog(shell, SWT.SAVE);
			fd.setFilterExtensions(new String[]{"*.txt", "*.csv"});
			fd.setFileName("metadata.txt");
			fd.setOverwrite(true);
			String path = fd.open();
			if(path == null)
				return;
			String sep = path.toLowerCase(Locale.ROOT).endsWith(".csv") ? "," : "\t";
			try (PrintWriter w = new PrintWriter(path, "UTF-8")) {
				for(String[] r : shown)
					w.println(sep.equals(",") ? csv(r[0]) + "," + csv(r[1]) : r[0] + "\t" + r[1]);
			} catch(Exception ex) {
				Importer.error("Could not save " + path + ":\n" + ex.getMessage());
			}
		});
		refresh.run();
		shell.setSize(860, 600);
		shell.open();
	}

	private static String csv(String s) {

		return "\"" + s.replace("\"", "\"\"") + "\"";
	}
}
