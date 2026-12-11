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

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;

import bfswt.Ui;
import ij.IJ;
import ij.Macro;
import loci.common.Location;
import loci.common.Region;
import loci.common.StatusEvent;
import loci.common.StatusListener;
import loci.formats.FilePattern;
import loci.formats.IFormatReader;
import loci.plugins.in.ImportProcess;
import loci.plugins.in.ImportStep;
import loci.plugins.in.ImporterOptions;

/**
 * Answers the steps of the Bio-Formats ImportProcess (it notifies each step before it is
 * done) with SWT dialogs, or from the macro options (series_1, c_begin_1, x_coordinate_1,
 * ...) without dialogs. Replaces the AWT ImporterPrompter of the Bio-Formats plugin.
 */
final class Prompter implements StatusListener {

	private final ImportProcess process;
	private final ImporterOptions options;
	private final boolean interactive;
	private final String macro;

	Prompter(ImportProcess process, boolean interactive, String macro) {

		this.process = process;
		this.options = process.getOptions();
		this.interactive = interactive;
		this.macro = macro;
	}

	public void statusUpdated(StatusEvent e) {

		if(process.wasCanceled() || e.getProgressMaximum() != ImportStep.COMPLETE.getStep())
			return;
		ImportStep step;
		try {
			step = ImportStep.getStep(e.getProgressValue());
		} catch(Exception ex) {
			return;
		}
		IJ.showStatus("Bio-Formats: " + step.getMessage());
		boolean ok = true;
		switch(step) {
			case FILE:
				ok = filePattern();
				break;
			case SERIES:
				ok = series();
				break;
			case DIM_ORDER:
				ok = swap();
				break;
			case RANGE:
				ok = range();
				break;
			case CROP:
				ok = crop();
				break;
			case COLORS:
				ok = colors();
				break;
			case COMPLETE:
				ok = memory();
				break;
			default:
				break;
		}
		if(!ok)
			process.cancel();
	}

	/* ---------- the series that will be opened ---------- */

	List<Integer> selectedSeries() {

		List<Integer> l = new ArrayList<>();
		int n = process.getSeriesCount();
		for(int s = 0; s < n; s++)
			if(n == 1 || options.openAllSeries() || options.isSeriesOn(s))
				l.add(s);
		return l;
	}

	/* ---------- FILE: the file pattern when files are grouped ---------- */

	private boolean filePattern() {

		if(!options.isGroupFiles() || !options.isLocal())
			return true;
		String id = options.getId();
		String pattern = null;
		try {
			pattern = FilePattern.findPattern(new Location(id));
		} catch(Exception e) {
		}
		if(pattern == null)
			pattern = id;
		if(!interactive) {
			return true;
		}
		String[] result = {pattern};
		String initial = pattern;
		boolean ok = Dialog.show("Bio-Formats File Stitching", "The files matching this pattern are grouped into one dataset.\n"
				+ "Numbers in <...> are ranges (e.g. <1-10>), choices in <...> are separated by commas (e.g. <A,B,C>).", c -> {
					c.setLayout(new org.eclipse.swt.layout.GridLayout(1, false));
					org.eclipse.swt.widgets.Text t = new org.eclipse.swt.widgets.Text(c, SWT.BORDER | SWT.SINGLE);
					org.eclipse.swt.layout.GridData gd = new org.eclipse.swt.layout.GridData(SWT.FILL, SWT.CENTER, true, false);
					gd.widthHint = 560;
					t.setLayoutData(gd);
					t.setText(initial);
					t.addListener(SWT.Modify, ev -> result[0] = t.getText());
				}, null);
		if(!ok)
			return false;
		if(!result[0].equals(id)) {
			options.setId(result[0]);
			options.setUsingPatternIds(true);
		}
		return true;
	}

	/* ---------- SERIES ---------- */

	private boolean series() {

		int n = process.getSeriesCount();
		if(n <= 1 || options.openAllSeries())
			return true;
		if(macro != null) {
			boolean any = false;
			for(int s = 0; s < n; s++) {
				boolean on = hasKey("series_" + (s + 1));
				options.setSeriesOn(s, on);
				any |= on;
			}
			if(!any)
				options.setSeriesOn(0, true);
			return true;
		}
		if(!interactive)
			return true;
		return SeriesDialog.show(process);
	}

	/* ---------- DIM_ORDER: swap dimensions ---------- */

	private boolean swap() {

		if(!options.isSwapDimensions() || !interactive)
			return true;
		return SwapDialog.show(process, selectedSeries());
	}

	/* ---------- RANGE ---------- */

	private boolean range() {

		if(!options.isSpecifyRanges())
			return true;
		List<Integer> series = selectedSeries();
		if(macro != null) {
			IFormatReader r = process.getReader();
			for(int s : series) {
				r.setSeries(s);
				int i = s + 1;
				int[] size = {r.getEffectiveSizeC(), r.getSizeZ(), r.getSizeT()};
				String[] d = {"c", "z", "t"};
				for(int j = 0; j < 3; j++) {
					int b = clamp(intKey(d[j] + "_begin_" + i, 1), 1, size[j]);
					int en = clamp(intKey(d[j] + "_end_" + i, size[j]), b, size[j]);
					int st = Math.max(1, intKey(d[j] + "_step_" + i, 1));
					setRange(s, j, b - 1, en - 1, st);
				}
			}
			return true;
		}
		if(!interactive)
			return true;
		return RangeDialog.show(process, series);
	}

	void setRange(int s, int dim, int begin, int end, int step) {

		if(dim == 0) {
			options.setCBegin(s, begin);
			options.setCEnd(s, end);
			options.setCStep(s, step);
		} else if(dim == 1) {
			options.setZBegin(s, begin);
			options.setZEnd(s, end);
			options.setZStep(s, step);
		} else {
			options.setTBegin(s, begin);
			options.setTEnd(s, end);
			options.setTStep(s, step);
		}
	}

	/* ---------- CROP ---------- */

	private boolean crop() {

		if(!options.doCrop())
			return true;
		List<Integer> series = selectedSeries();
		if(macro != null) {
			IFormatReader r = process.getReader();
			for(int s : series) {
				r.setSeries(s);
				int i = s + 1, w = r.getSizeX(), h = r.getSizeY();
				int x = clamp(intKey("x_coordinate_" + i, 0), 0, w - 1);
				int y = clamp(intKey("y_coordinate_" + i, 0), 0, h - 1);
				int cw = clamp(intKey("width_" + i, w), 1, w - x);
				int ch = clamp(intKey("height_" + i, h), 1, h - y);
				options.setCropRegion(s, new Region(x, y, cw, ch));
			}
			return true;
		}
		if(!interactive)
			return true;
		return CropDialog.show(process, series);
	}

	/* ---------- COLORS: custom channel colors ---------- */

	private boolean colors() {

		if(!options.isColorModeCustom() || !interactive)
			return true;
		return ColorsDialog.show(process, selectedSeries());
	}

	/* ---------- COMPLETE: enough memory? ---------- */

	private boolean memory() {

		if(!interactive || options.isVirtual() || options.isViewNone())
			return true;
		long need = process.getMemoryUsage();
		long avail = IJ.maxMemory() - IJ.currentMemory();
		if(need <= 0 || need < avail)
			return true;
		int answer = Ui.sync(() -> {
			MessageBox mb = new MessageBox(Ui.parent() != null ? Ui.parent() : new Shell(Ui.display()), SWT.ICON_WARNING | SWT.YES | SWT.NO | SWT.CANCEL);
			mb.setText("Bio-Formats: Memory");
			mb.setMessage("The data needs about " + need / (1 << 20) + " MB, available are about " + avail / (1 << 20) + " MB.\n\n"
					+ "Open it as a virtual stack (planes are read when shown)?\n\nYes: virtual stack    No: open anyway    Cancel: do not open");
			return mb.open();
		});
		if(answer == SWT.CANCEL)
			return false;
		if(answer == SWT.YES)
			options.setVirtual(true);
		return true;
	}

	/* ---------- macro values ---------- */

	private boolean hasKey(String key) {

		return macro != null && Pattern.compile("(^|\\s)" + Pattern.quote(key) + "(\\s|=|$)").matcher(macro).find();
	}

	private int intKey(String key, int def) {

		if(macro == null)
			return def;
		String v = Macro.getValue(macro, key, null);
		if(v == null)
			return def;
		try {
			return (int)Double.parseDouble(v);
		} catch(NumberFormatException e) {
			return def;
		}
	}

	static int clamp(int v, int min, int max) {

		return Math.max(min, Math.min(max, v));
	}
}
