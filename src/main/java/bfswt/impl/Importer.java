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
import java.util.Locale;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;

import bfswt.Ui;
import ij.IJ;
import ij.ImagePlus;
import ij.Macro;
import ij.io.OpenDialog;
import ij.plugin.frame.Recorder;
import loci.common.Region;
import loci.common.StatusEvent;
import loci.common.StatusListener;
import loci.formats.FormatException;
import loci.formats.ImageReader;
import loci.plugins.in.ImagePlusReader;
import loci.plugins.in.ImportProcess;
import loci.plugins.in.ImporterOptions;
import loci.plugins.util.ROIHandler;

/**
 * The Bio-Formats importer with an SWT user interface. Uses the Bio-Formats import pipeline
 * (ImportProcess, ImagePlusReader); the AWT/Swing dialogs and windows of the Bio-Formats
 * plugin are replaced by SWT dialogs (Prompter) and windows (MetadataWindow, OmeXmlWindow).
 * Loaded by bfswt.BioFormatsSWT only if Bio-Formats is installed.
 */
public class Importer {

	static final String TITLE = "Bio-Formats (SWT)";
	/** View stack choices that work in SWTImageJ (the Data Browser is an AWT window) */
	static final String[] VIEWS = {ImporterOptions.VIEW_HYPERSTACK, ImporterOptions.VIEW_STANDARD, ImporterOptions.VIEW_NONE};

	/**
	 * Runs the importer. arg: "importer" (file dialog and options), "url" (a URL), "windowless"
	 * (file dialog, the last options, no further dialogs). With macro options (run("...",
	 * "open=[...] ...")) no dialog is shown.
	 */
	public void run(String arg) {

		try {
			loci.common.DebugTools.setRootLevel("WARN");
		} catch(Throwable e) {
		}
		String macro = Macro.getOptions();
		boolean macroMode = macro != null && !macro.trim().isEmpty();
		ImporterOptions options;
		try {
			options = new ImporterOptions();
			options.loadOptions();
		} catch(Exception e) {
			IJ.handleException(e);
			return;
		}
		boolean interactive = !macroMode && !"windowless".equals(arg);
		if(macroMode) {
			parseMacro(options, macro);
			if(options.getId() == null || options.getId().isEmpty()) {
				IJ.error(TITLE, "No file specified (open=[...]).");
				return;
			}
		} else {
			boolean url = "url".equals(arg);
			options.setLocation(url ? ImporterOptions.LOCATION_HTTP : ImporterOptions.LOCATION_LOCAL);
			String id = url ? chooseUrl() : chooseFile();
			if(id == null)
				return;
			options.setId(id);
			if(interactive) {
				if(!MainDialog.show(options))
					return;
			}
			options.saveOptions();
		}
		if(!isSupportedView(options.getStackFormat()))
			options.setStackFormat(ImporterOptions.VIEW_HYPERSTACK);
		importData(options, interactive, macroMode ? macro : null);
	}

	/**
	 * Sets the options from macro options with the keywords of the Bio-Formats importer
	 * dialog (as ImageJ's GenericDialog reads them): a checkbox is on if its keyword is
	 * present, choices are "keyword=value" or "keyword=[value with spaces]".
	 */
	static void parseMacro(ImporterOptions o, String macro) {

		String id = Macro.getValue(macro, "open", null);
		o.setId(id);
		String m = " " + macro + " ";
		for(String k : BOOLEAN_KEYS) {
			String mk = macroKey(o, k);
			if(mk != null)
				o.setValue(k, java.util.regex.Pattern.compile("\\s" + java.util.regex.Pattern.quote(mk) + "(\\s|=)").matcher(m).find());
		}
		for(String k : STRING_KEYS) {
			String mk = macroKey(o, k);
			String v = mk != null ? Macro.getValue(macro, mk, null) : null;
			if(v != null && o.isPossible(k, v))
				o.setValue(k, v);
		}
		if(id != null && (id.startsWith("http://") || id.startsWith("https://")))
			o.setLocation(ImporterOptions.LOCATION_HTTP);
	}

	static boolean isSupportedView(String view) {

		for(String v : VIEWS)
			if(v.equals(view))
				return true;
		return false;
	}

	/** Reads and shows the data of the options (also usable from code). */
	public static ImagePlus[] importData(ImporterOptions options, boolean interactive, String macro) {

		ImportProcess process = null;
		boolean keepReader = false;
		try {
			IJ.showStatus("Bio-Formats: analyzing " + options.getId());
			process = new ImportProcess(options);
			Prompter prompter = new Prompter(process, interactive, macro);
			process.addStatusListener(prompter);
			if(!process.execute() || process.wasCanceled()) {
				IJ.showStatus("");
				return null;
			}
			if(options.isShowMetadata())
				MetadataWindow.show(process);
			if(options.isShowOMEXML())
				OmeXmlWindow.show(process);
			ImagePlus[] imps = new ImagePlus[0];
			if(!options.isViewNone()) {
				ImagePlusReader reader = new ImagePlusReader(process);
				reader.addStatusListener(new Progress());
				long t0 = System.currentTimeMillis();
				imps = reader.openImagePlus();
				IJ.showProgress(1.0);
				for(ImagePlus imp : imps)
					imp.show();
				if(options.showROIs())
					ROIHandler.openROIs(process.getOMEMetadata(), imps, false, options.getROIsMode());
				keepReader = options.isVirtual();
				IJ.showStatus("Bio-Formats: " + imps.length + " image" + (imps.length == 1 ? "" : "s") + " in " + (System.currentTimeMillis() - t0) / 1000.0 + " s");
			}
			record(options, process);
			return imps;
		} catch(FormatException | java.io.IOException | RuntimeException e) {
			IJ.showStatus("");
			if(isDicom(options.getId()) && !options.isUngroupFiles()) {
				/*
				 * The DICOM reader groups the DICOM files of the folder with the same series number into
				 * one dataset; unrelated files (e.g. all files written by the Bio-Formats DICOM writer
				 * have series number 1) make it fail. Read this file alone.
				 */
				closeReader(process);
				process = null;
				IJ.log("Bio-Formats (SWT): " + new java.io.File(options.getId()).getName() + " could not be read together with the other DICOM files of its folder ("
						+ e.getMessage() + "); reading it alone (\"Open files individually\").");
				options.setUngroupFiles(true);
				options.setGroupFiles(false);
				return importData(options, interactive, macro);
			}
			error("Bio-Formats could not read\n" + options.getId() + "\n\n" + e);
			IJ.log("Bio-Formats (SWT): " + e);
			return null;
		} catch(OutOfMemoryError e) {
			IJ.showStatus("");
			error("Not enough memory to open the data.\nUse \"Use virtual stack\", \"Specify range\" or \"Crop on import\", or increase the memory (Edit > Options > Memory).");
			return null;
		} finally {
			/* A virtual stack reads its planes later and keeps the reader open */
			if(!keepReader)
				closeReader(process);
		}
	}

	private static void closeReader(ImportProcess process) {

		try {
			if(process != null && process.getReader() != null)
				process.getReader().close();
		} catch(Exception e) {
		}
	}

	private static boolean isDicom(String id) {

		String n = id == null ? "" : id.toLowerCase();
		return n.endsWith(".dcm") || n.endsWith(".dicom") || n.endsWith(".dic");
	}

	/** Progress of reading the planes in the ImageJ status bar. */
	static class Progress implements StatusListener {

		public void statusUpdated(StatusEvent e) {

			int max = e.getProgressMaximum();
			if(max > 0)
				IJ.showProgress(e.getProgressValue(), max);
			String msg = e.getStatusMessage();
			if(msg != null && !msg.isEmpty())
				IJ.showStatus(msg);
		}
	}

	private String chooseFile() {

		String dir = OpenDialog.getDefaultDirectory();
		return Ui.sync(() -> {
			FileDialog fd = new FileDialog(new Shell(Ui.display()), SWT.OPEN);
			fd.setText("Bio-Formats Import");
			if(dir != null)
				fd.setFilterPath(dir);
			String[] suffixes = getSuffixes();
			if(suffixes != null) {
				StringBuilder sb = new StringBuilder();
				for(String s : suffixes)
					sb.append(sb.length() > 0 ? ";" : "").append("*.").append(s);
				fd.setFilterExtensions(new String[]{"*.*", sb.toString()});
				fd.setFilterNames(new String[]{"All files", "All supported formats"});
			}
			String path = fd.open();
			fd.getParent().dispose();
			if(path != null)
				OpenDialog.setDefaultDirectory(new java.io.File(path).getParent());
			return path;
		});
	}

	static String[] getSuffixes() {

		try {
			return new ImageReader().getSuffixes();
		} catch(Throwable e) {
			return null;
		}
	}

	private String chooseUrl() {

		return Ui.sync(() -> {
			InputDialog d = new InputDialog(Ui.parent(), "Bio-Formats Import (URL)", "URL of the file (http:// or https://):", "https://");
			String url = d.open();
			return url == null || url.trim().length() < 9 ? null : url.trim();
		});
	}

	static void error(String msg) {

		Ui.sync(() -> {
			MessageBox mb = new MessageBox(Ui.parent() != null ? Ui.parent() : new Shell(Ui.display()), SWT.ICON_ERROR | SWT.OK);
			mb.setText(TITLE);
			mb.setMessage(msg);
			mb.open();
		});
	}

	/* ---------- Macro recorder: the same keywords as the Bio-Formats importer ---------- */

	/** The macro keyword of an option: the label up to the first space ("Color_mode:" -> color_mode). */
	static String macroKey(ImporterOptions o, String key) {

		String label = o.getLabel(key);
		if(label == null)
			return null;
		int sp = label.indexOf(' ');
		String k = sp > 0 ? label.substring(0, sp) : label;
		return k.replace(":", "").toLowerCase(Locale.ROOT);
	}

	static final String[] BOOLEAN_KEYS = {ImporterOptions.KEY_AUTOSCALE, ImporterOptions.KEY_CONCATENATE, ImporterOptions.KEY_CROP, ImporterOptions.KEY_GROUP_FILES, ImporterOptions.KEY_UNGROUP_FILES, ImporterOptions.KEY_OPEN_ALL_SERIES, ImporterOptions.KEY_SHOW_METADATA, ImporterOptions.KEY_SHOW_OME_XML, ImporterOptions.KEY_SHOW_ROIS, ImporterOptions.KEY_SPECIFY_RANGES, ImporterOptions.KEY_SPLIT_Z, ImporterOptions.KEY_SPLIT_T, ImporterOptions.KEY_SPLIT_C, ImporterOptions.KEY_SWAP_DIMS, ImporterOptions.KEY_VIRTUAL, ImporterOptions.KEY_STITCH_TILES};
	static final String[] STRING_KEYS = {ImporterOptions.KEY_COLOR_MODE, ImporterOptions.KEY_ROIS_MODE, ImporterOptions.KEY_STACK_FORMAT, ImporterOptions.KEY_STACK_ORDER};

	/** The macro options of an import as key/value pairs (value null: a checkbox). */
	public static List<String[]> macroPairs(ImporterOptions o, ImportProcess process) {

		List<String[]> p = new ArrayList<>();
		p.add(new String[]{"open", o.getId()});
		for(String k : BOOLEAN_KEYS)
			if(o.isSet(k))
				p.add(new String[]{macroKey(o, k), null});
		for(String k : STRING_KEYS) {
			String v = o.getValue(k);
			if(v != null)
				p.add(new String[]{macroKey(o, k), v});
		}
		int n = process != null ? process.getSeriesCount() : 1;
		for(int s = 0; s < n; s++) {
			boolean on = o.openAllSeries() || n == 1 || o.isSeriesOn(s);
			if(!on)
				continue;
			int i = s + 1;
			if(n > 1 && !o.openAllSeries())
				p.add(new String[]{"series_" + i, null});
			if(o.isSpecifyRanges() && process != null) {
				String[] d = {"c", "z", "t"};
				int[][] v = {{process.getCBegin(s) + 1, process.getCEnd(s) + 1, process.getCStep(s)}, {process.getZBegin(s) + 1, process.getZEnd(s) + 1, process.getZStep(s)}, {process.getTBegin(s) + 1, process.getTEnd(s) + 1, process.getTStep(s)}};
				for(int j = 0; j < 3; j++) {
					p.add(new String[]{d[j] + "_begin_" + i, "" + v[j][0]});
					p.add(new String[]{d[j] + "_end_" + i, "" + v[j][1]});
					p.add(new String[]{d[j] + "_step_" + i, "" + v[j][2]});
				}
			}
			if(o.doCrop()) {
				Region r = o.getCropRegion(s);
				if(r != null) {
					p.add(new String[]{"x_coordinate_" + i, "" + r.x});
					p.add(new String[]{"y_coordinate_" + i, "" + r.y});
					p.add(new String[]{"width_" + i, "" + r.width});
					p.add(new String[]{"height_" + i, "" + r.height});
				}
			}
		}
		return p;
	}

	/** The macro options as one string, e.g. "open=[...] autoscale color_mode=Composite ...". */
	public static String macroOptions(ImporterOptions o, ImportProcess process) {

		StringBuilder sb = new StringBuilder();
		for(String[] kv : macroPairs(o, process)) {
			if(sb.length() > 0)
				sb.append(' ');
			sb.append(kv[0]);
			if(kv[1] != null)
				sb.append('=').append(kv[1].contains(" ") || kv[0].equals("open") ? "[" + kv[1] + "]" : kv[1]);
		}
		return sb.toString();
	}

	/* Records run("Bio-Formats (SWT)...", "<options>") with the command the menu started */
	private static void record(ImporterOptions o, ImportProcess process) {

		if(!Recorder.record || Macro.getOptions() != null)
			return;
		try {
			for(String[] kv : macroPairs(o, process)) {
				if(kv[0].equals("open"))
					Recorder.recordPath("open", kv[1]);
				else if(kv[1] == null)
					Recorder.recordOption(kv[0]);
				else
					Recorder.recordOption(kv[0], kv[1]);
			}
		} catch(Throwable e) {
		}
	}
}
