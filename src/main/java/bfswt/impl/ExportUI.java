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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;

import bfswt.Ui;
import ij.IJ;
import ij.CompositeImage;
import ij.ImagePlus;
import ij.ImageStack;
import ij.measure.Calibration;
import ij.process.ImageProcessor;
import ij.process.LUT;
import ij.Macro;
import ij.Prefs;
import ij.WindowManager;
import ij.io.OpenDialog;
import ij.plugin.frame.Recorder;
import ij.process.ColorProcessor;
import ij.process.FloatProcessor;
import ij.process.ShortProcessor;
import loci.common.DebugTools;
import loci.formats.FormatTools;
import loci.formats.IFormatWriter;
import loci.formats.ImageWriter;
import loci.common.DataTools;
import loci.formats.MetadataTools;
import loci.formats.meta.IMetadata;
import loci.formats.out.CellH5Writer;
import loci.formats.out.DicomWriter;
import loci.formats.out.TiffWriter;
import loci.plugins.util.ROIHandler;

/**
 * SWT exporter: the options are chosen in SWT dialogs, the files are written with the writers
 * of Bio-Formats (ImageWriter: OME-TIFF, TIFF, OME-XML, ICS, AVI, PNG, JPEG, ...) and OME metadata
 * (dimensions, calibration, channel colors, ROIs).
 * <p>
 * Macro keywords (as recorded by the Bio-Formats exporter): save=[path] compression=[type]
 * export (ROIs) write_each_z_section write_each_timepoint write_each_channel use (zero padding)
 * do_not_save_lookup_tables.
 */
public class ExportUI {

	private static final String PREF = "bfswt.export.";

	/** The options of one export. */
	static final class Options {
		String path;
		String compression;
		boolean saveRoi, splitZ, splitC, splitT, padded, noLuts;
	}

	public void run(String arg) {

		DebugTools.setRootLevel("WARN");
		ImagePlus imp = WindowManager.getCurrentImage();
		if(imp == null) {
			IJ.noImage();
			return;
		}
		String macro = Macro.getOptions();
		Options o;
		if(macro != null) {
			o = parseMacro(macro);
			if(o.path == null) {
				Importer.error("The macro has no \"save=[path]\".");
				return;
			}
		} else {
			o = new Options();
			o.path = chooseFile(imp);
			if(o.path == null)
				return;
			if(!optionsDialog(imp, o))
				return;
			save(o);
		}
		forceSplitForSinglePlaneFormats(imp, o);
		String error = checkPixelType(imp, o.path);
		if(error != null) {
			Importer.error(error);
			return;
		}
		if(o.splitZ || o.splitC || o.splitT) {
			/* The windowless exporter does not overwrite split files: ask and delete them first */
			List<File> existing = existingSplitFiles(o.path);
			if(!existing.isEmpty()) {
				if(macro == null && !confirm(existing.size() + " files of this export already exist (e.g. " + existing.get(0).getName() + ").\n\nReplace them?"))
					return;
				for(File f : existing)
					f.delete();
			}
		}
		export(imp, o);
		if(macro == null)
			record(o);
	}

	/**
	 * Writes the image with the Bio-Formats writers (one file, or one file per Z/C/T if split).
	 * <p>
	 * The exporter class of the Bio-Formats plugin (loci.plugins.out.Exporter) cannot be used: its
	 * code passes the ImageJ window to a Swing file chooser as java.awt.Component, and in SWTImageJ
	 * ij.ImageJ is no AWT component, so the class fails the bytecode verification (VerifyError).
	 */
	/** The last export error (for tests and logging). */
	static Throwable lastError;
	/** No error dialog (tests). */
	static boolean quiet;
	private static boolean dicomNoteShown;

	/** A physical length in absolute units (pixel or reference frame units are not). */
	private static boolean hasLength(ome.units.quantity.Length l) {

		return l != null && l.unit() != ome.units.UNITS.PIXEL && l.unit() != ome.units.UNITS.REFERENCEFRAME && l.value().doubleValue() > 0;
	}

	/** True if there are ROIs to export: an overlay of the current image or ROIs in the ROI Manager. */
	static boolean hasRois() {

		ImagePlus cur = WindowManager.getCurrentImage();
		if(cur != null && cur.getOverlay() != null && cur.getOverlay().size() > 0)
			return true;
		ij.plugin.frame.RoiManager rm = ij.plugin.frame.RoiManager.getInstance();
		return rm != null && rm.getCount() > 0;
	}

	static void export(ImagePlus imp, Options o) {

		lastError = null;
		dicomNoteShown = false;

		long t0 = System.currentTimeMillis();
		int nC = imp.getNChannels(), nZ = imp.getNSlices(), nT = imp.getNFrames();
		if(imp.getStackSize() != nC * nZ * nT) {
			/* Inconsistent dimensions: write the stack as Z */
			nC = 1;
			nT = 1;
			nZ = imp.getStackSize();
		}
		int fz = o.splitZ ? nZ : 1, fc = o.splitC ? nC : 1, ft = o.splitT ? nT : 1;
		int files = fz * fc * ft, done = 0, planes = nC * nZ * nT;
		File out = new File(o.path);
		String name = out.getName();
		int dot = name.indexOf('.');
		String base = dot > 0 ? name.substring(0, dot) : name, ext = dot > 0 ? name.substring(dot) : "";
		try {
			for(int t = 0; t < ft; t++)
				for(int c = 0; c < fc; c++)
					for(int z = 0; z < fz; z++) {
						String path = o.path;
						if(files > 1) {
							String n = base + (o.splitZ ? "_Z" + index(z, nZ, o.padded) : "") + (o.splitC ? "_C" + index(c, nC, o.padded) : "")
									+ (o.splitT ? "_T" + index(t, nT, o.padded) : "") + ext;
							path = new File(out.getAbsoluteFile().getParentFile(), n).getPath();
						}
						int sz = o.splitZ ? 1 : nZ, sc = o.splitC ? 1 : nC, st = o.splitT ? 1 : nT;
						int[] c0 = {o.splitC ? c : 0}, z0 = {o.splitZ ? z : 0}, t0s = {o.splitT ? t : 0};
						done = writeFile(imp, o, path, nC, nZ, nT, c0[0], sc, z0[0], sz, t0s[0], st, done, planes);
					}
		} catch(Throwable e) {
			lastError = e;
			IJ.showProgress(1.0);
			if(files == 1)
				new File(o.path).delete(); // no partial file
			java.io.StringWriter sw = new java.io.StringWriter();
			e.printStackTrace(new java.io.PrintWriter(sw));
			IJ.log("Bio-Formats (SWT): could not write " + o.path + " (" + imp.getWidth() + "x" + imp.getHeight() + ", c" + imp.getNChannels() + " z"
					+ imp.getNSlices() + " t" + imp.getNFrames() + ", " + imp.getBitDepth() + "-bit; compression " + o.compression + ", ROIs " + o.saveRoi
					+ ", split Z/C/T " + o.splitZ + "/" + o.splitC + "/" + o.splitT + ")\n" + sw);
			if(!quiet)
				Importer.error("Could not write\n" + o.path + "\n\n" + e);
			return;
		}
		IJ.showProgress(1.0);
		IJ.showStatus("Bio-Formats: saved " + (files > 1 ? files + " files" : name) + " (" + (System.currentTimeMillis() - t0) + " ms)");
	}

	/** File index: 0-based like the Bio-Formats exporter, padded with zeros if wanted. */
	private static String index(int i, int n, boolean padded) {

		String s = String.valueOf(i);
		if(!padded)
			return s;
		int digits = String.valueOf(n - 1).length();
		while(s.length() < digits)
			s = "0" + s;
		return s;
	}

	/** Writes the planes c0..c0+sc-1, z0.., t0.. into one file (order XYCZT). Returns the planes written so far. */
	private static int writeFile(ImagePlus imp, Options o, String path, int nC, int nZ, int nT, int c0, int sc, int z0, int sz, int t0, int st,
			int done, int total) throws Exception {

		new File(path).delete(); // the TIFF writers would append
		boolean rgb = imp.getProcessor() instanceof ColorProcessor;
		/* Writers without interleaved RGB samples (CellH5): R, G and B as three channels */
		boolean rgbChannels = rgb && writer(path) instanceof CellH5Writer;
		ImageProcessor ip0 = imp.getStack().getProcessor(1);
		String type = rgb || ip0 instanceof ij.process.ByteProcessor ? "uint8" : ip0 instanceof ShortProcessor ? "uint16" : "float";
		int spp = rgb && !rgbChannels ? 3 : 1;
		int perChannel = rgbChannels ? 3 : 1;
		IMetadata store = MetadataTools.createOMEXMLMetadata();
		String title = imp.getTitle();
		MetadataTools.populateMetadata(store, 0, title, false, "XYCZT", type, imp.getWidth(), imp.getHeight(), sz, sc * perChannel * spp, st, spp);
		Calibration cal = imp.getCalibration();
		if(cal.scaled()) {
			store.setPixelsPhysicalSizeX(FormatTools.getPhysicalSizeX(cal.pixelWidth, cal.getXUnit()), 0);
			store.setPixelsPhysicalSizeY(FormatTools.getPhysicalSizeY(cal.pixelHeight, cal.getYUnit()), 0);
			if(nZ > 1)
				store.setPixelsPhysicalSizeZ(FormatTools.getPhysicalSizeZ(cal.pixelDepth, cal.getZUnit()), 0);
		}
		if(writer(path) instanceof DicomWriter && !hasLength(store.getPixelsPhysicalSizeX(0))) {
			/*
			 * The DICOM writer of Bio-Formats needs a pixel size: in its tiled mode it reads it without
			 * a null check (NullPointerException "physicalX is null"); without one it assumes 1 mm.
			 */
			store.setPixelsPhysicalSizeX(new ome.units.quantity.Length(1.0, ome.units.UNITS.MICROMETER), 0);
			store.setPixelsPhysicalSizeY(new ome.units.quantity.Length(1.0, ome.units.UNITS.MICROMETER), 0);
			if(!dicomNoteShown) {
				IJ.log("Bio-Formats (SWT): " + imp.getTitle() + " has no spatial calibration; the DICOM file stores 1 \u00b5m per pixel.");
				dicomNoteShown = true;
			}
		}
		if(cal.frameInterval > 0)
			store.setPixelsTimeIncrement(FormatTools.getTime(cal.frameInterval, cal.getTimeUnit()), 0);
		if(!o.noLuts && imp instanceof CompositeImage && !rgb) {
			CompositeImage ci = (CompositeImage) imp;
			for(int c = 0; c < sc; c++) {
				LUT lut = ci.getChannelLut(c0 + c + 1);
				int argb = lut.getRGB(255);
				store.setChannelColor(new ome.xml.model.primitives.Color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, 255), 0, c);
			}
		}
		if(o.saveRoi && hasRois()) {
			try {
				ROIHandler.saveROIs(store);
			} catch(Throwable e) {
				IJ.log("Bio-Formats (SWT): the ROIs could not be exported (" + e + "); the image is saved without them.");
			}
		}
		try (ImageWriter w = new ImageWriter()) {
			w.setMetadataRetrieve(store);
			w.setWriteSequentially(true);
			w.setInterleaved(rgb && !rgbChannels);
			IFormatWriter fw = w.getWriter(path);
			long bytes = (long) imp.getWidth() * imp.getHeight() * spp * sz * sc * st * (type.equals("uint8") ? 1 : type.equals("uint16") ? 2 : 4);
			if(fw instanceof TiffWriter && bytes > 3_500_000_000L)
				((TiffWriter) fw).setBigTiff(true);
			w.setId(path);
			if(o.compression != null) {
				String[] usable = usableCompressions(w, imp);
				if(usable != null && java.util.Arrays.asList(usable).contains(o.compression))
					w.setCompression(o.compression);
				else if(!dicomNoteShown && usable != null) {
					IJ.log("Bio-Formats (SWT): compression \"" + o.compression + "\" cannot be used for this image and format; written uncompressed.");
					dicomNoteShown = true;
				}
			}
			ImageStack stack = imp.getStack();
			int plane = 0;
			for(int t = 0; t < st; t++)
				for(int z = 0; z < sz; z++)
					for(int c = 0; c < sc; c++) {
						int n = nC * nZ * nT == imp.getStackSize() ? imp.getStackIndex(c0 + c + 1, z0 + z + 1, t0 + t + 1) : z0 + z + 1;
						ImageProcessor ip = stack.getProcessor(n);
						if(rgbChannels)
							for(int k = 0; k < 3; k++)
								w.saveBytes(plane++, ((ColorProcessor) ip).getChannel(k + 1));
						else
							w.saveBytes(plane++, bytes(ip));
						IJ.showProgress(++done, total);
					}
		}
		return done;
	}

	/** The pixels of a plane as big-endian bytes (RGB interleaved). */
	private static byte[] bytes(ImageProcessor ip) {

		Object p = ip.getPixels();
		if(p instanceof byte[])
			return (byte[]) p;
		if(p instanceof short[])
			return DataTools.shortsToBytes((short[]) p, false);
		if(p instanceof float[])
			return DataTools.floatsToBytes((float[]) p, false);
		int[] rgb = (int[]) p;
		byte[] b = new byte[rgb.length * 3];
		for(int i = 0, j = 0; i < rgb.length; i++) {
			b[j++] = (byte) (rgb[i] >> 16);
			b[j++] = (byte) (rgb[i] >> 8);
			b[j++] = (byte) rgb[i];
		}
		return b;
	}

	/* ---------- file selection ---------- */

	/** The writable formats: name -> suffixes. */
	static Map<String, String[]> formats() {

		Map<String, String[]> m = new LinkedHashMap<>();
		for(IFormatWriter w : new ImageWriter().getWriters())
			m.put(w.getFormat(), w.getSuffixes());
		return m;
	}

	private static String chooseFile(ImagePlus imp) {

		Map<String, String[]> formats = formats();
		List<String> names = new ArrayList<>(), exts = new ArrayList<>();
		int ome = 0;
		for(Map.Entry<String, String[]> e : formats.entrySet()) {
			StringBuilder ext = new StringBuilder();
			for(String s : e.getValue())
				ext.append(ext.length() > 0 ? ";" : "").append("*.").append(s);
			if(e.getKey().startsWith("OME-TIFF"))
				ome = names.size();
			names.add(e.getKey() + " (" + ext.toString().replace(";", ", ") + ")");
			exts.add(ext.toString());
		}
		/* OME-TIFF first: the format that keeps all metadata */
		names.add(0, names.remove(ome));
		exts.add(0, exts.remove(ome));
		String title = imp.getTitle();
		int dot = title.lastIndexOf('.');
		if(dot > 0 && title.length() - dot <= 5)
			title = title.substring(0, dot);
		if(title.endsWith(".ome"))
			title = title.substring(0, title.length() - 4);
		String name = title.replaceAll("[\\\\/:*?\"<>|]", "_") + ".ome.tif";
		String dir = Prefs.get(PREF + "dir", OpenDialog.getDefaultDirectory());
		return Ui.sync(() -> {
			FileDialog fd = new FileDialog(Ui.parent() != null ? Ui.parent() : new Shell(Ui.display()), SWT.SAVE);
			fd.setText("Bio-Formats Exporter (SWT)");
			fd.setFilterNames(names.toArray(new String[0]));
			fd.setFilterExtensions(exts.toArray(new String[0]));
			if(dir != null)
				fd.setFilterPath(dir);
			fd.setFileName(name);
			fd.setOverwrite(true);
			String p = fd.open();
			if(p == null)
				return null;
			/* The format of the chosen filter if the name has no writable suffix */
			if(!isWritable(p)) {
				int i = Math.max(0, fd.getFilterIndex());
				p += "." + exts.get(i).split(";")[0].substring(2);
			}
			Prefs.set(PREF + "dir", new File(p).getParent());
			return p;
		});
	}

	static boolean isWritable(String path) {

		try {
			new ImageWriter().getWriter(path);
			return true;
		} catch(Exception e) {
			return false;
		}
	}

	/* ---------- options ---------- */

	static boolean optionsDialog(ImagePlus imp, Options o) {

		IFormatWriter w = writer(o.path);
		if(w == null) {
			Importer.error("No Bio-Formats writer for\n" + o.path);
			return false;
		}
		String[] codecs = usableCompressions(w, imp);
		boolean multiple = w.canDoStacks();
		String format = w.getFormat();
		String last = Prefs.get(PREF + "compression", null);
		Combo[] compression = {null};
		Button[] b = new Button[6];
		String msg = "Image: " + imp.getTitle() + " (" + imp.getWidth() + " x " + imp.getHeight() + ", c" + imp.getNChannels()
				+ " z" + imp.getNSlices() + " t" + imp.getNFrames() + ", " + imp.getBitDepth() + "-bit)\nFile: "
				+ new File(o.path).getName() + "  (" + format + ")";
		return Dialog.show("Bio-Formats Exporter (SWT)", msg, c -> {
			c.setLayout(new GridLayout(1, false));
			Group g1 = group(c, "Options");
			if(codecs != null && codecs.length > 0) {
				Label l = new Label(g1, SWT.NONE);
				l.setText("Compression type:");
				compression[0] = new Combo(g1, SWT.READ_ONLY);
				compression[0].setItems(codecs);
				int i = last == null ? 0 : java.util.Arrays.asList(codecs).indexOf(last);
				compression[0].select(Math.max(0, i));
				compression[0].setEnabled(codecs.length > 1);
			}
			b[0] = check(g1, "Export ROIs", Prefs.get(PREF + "roi", true), 2);
			b[1] = check(g1, "Do not save lookup tables", Prefs.get(PREF + "noluts", false), 2);
			Group g2 = group(c, "Multiple files");
			b[2] = check(g2, "Write each Z section to a separate file", Prefs.get(PREF + "splitz", false), 2);
			b[3] = check(g2, "Write each timepoint to a separate file", Prefs.get(PREF + "splitt", false), 2);
			b[4] = check(g2, "Write each channel to a separate file", Prefs.get(PREF + "splitc", false), 2);
			b[5] = check(g2, "Use zero padding for filename indexes", Prefs.get(PREF + "padded", false), 2);
			b[2].setEnabled(imp.getNSlices() > 1);
			b[3].setEnabled(imp.getNFrames() > 1);
			b[4].setEnabled(imp.getNChannels() > 1);
			String note = !multiple && imp.getStackSize() > 1 ? format + " stores one plane per file: the planes are written to separate files."
					: w instanceof DicomWriter && imp.getNFrames() > 1 ? "DICOM stores one timepoint per file: each timepoint is written to a separate file." : null;
			if(note != null) {
				Label l = new Label(c, SWT.WRAP);
				l.setText(note);
				GridData gd = new GridData(SWT.FILL, SWT.TOP, true, false);
				gd.widthHint = 420;
				l.setLayoutData(gd);
			}
		}, () -> {
			o.compression = compression[0] != null ? compression[0].getText() : null;
			o.saveRoi = b[0].getSelection();
			o.noLuts = b[1].getSelection();
			o.splitZ = b[2].getEnabled() && b[2].getSelection();
			o.splitT = b[3].getEnabled() && b[3].getSelection();
			o.splitC = b[4].getEnabled() && b[4].getSelection();
			o.padded = b[5].getSelection();
			return true;
		});
	}

	private static Group group(org.eclipse.swt.widgets.Composite c, String text) {

		Group g = new Group(c, SWT.NONE);
		g.setText(text);
		g.setLayout(new GridLayout(2, false));
		g.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
		return g;
	}

	private static Button check(org.eclipse.swt.widgets.Composite c, String text, boolean on, int span) {

		Button b = new Button(c, SWT.CHECK);
		b.setText(text);
		b.setSelection(on);
		b.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, span, 1));
		return b;
	}

	private static void save(Options o) {

		if(o.compression != null)
			Prefs.set(PREF + "compression", o.compression);
		Prefs.set(PREF + "roi", o.saveRoi);
		Prefs.set(PREF + "noluts", o.noLuts);
		Prefs.set(PREF + "splitz", o.splitZ);
		Prefs.set(PREF + "splitt", o.splitT);
		Prefs.set(PREF + "splitc", o.splitC);
		Prefs.set(PREF + "padded", o.padded);
	}

	/** The compression types of the writer that work for the image (JPEG only for 8-bit and RGB). */
	static String[] usableCompressions(IFormatWriter w, ImagePlus imp) {

		String[] all = w.getCompressionTypes();
		if(all == null || imp.getBitDepth() == 8 || imp.getBitDepth() == 24)
			return all;
		List<String> l = new ArrayList<>();
		for(String c : all)
			if(!c.equals("JPEG"))
				l.add(c);
		return l.toArray(new String[0]);
	}

	/* ---------- checks ---------- */

	/**
	 * The Bio-Formats writer for the file name (not opened), or null. Such writers must not be
	 * closed: CellH5Writer.close() throws a NullPointerException if no file was opened.
	 */
	static IFormatWriter writer(String path) {

		try {
			return new ImageWriter().getWriter(path);
		} catch(Exception e) {
			return null;
		}
	}

	/**
	 * Limits of some formats: one plane per file (JPEG, ...): every plane goes to a separate file;
	 * DICOM: one file per timepoint.
	 */
	static void forceSplitForSinglePlaneFormats(ImagePlus imp, Options o) {

		IFormatWriter w = writer(o.path);
		if(w == null)
			return;
		if(!w.canDoStacks() && imp.getStackSize() > 1) {
			o.splitZ |= imp.getNSlices() > 1;
			o.splitT |= imp.getNFrames() > 1;
			o.splitC |= imp.getNChannels() > 1;
		}
		/* The DICOM writer accepts one timepoint per file */
		if(w instanceof DicomWriter && imp.getNFrames() > 1)
			o.splitT = true;
	}

	/** An error message if the format cannot store the pixel type of the image, else null. */
	static String checkPixelType(ImagePlus imp, String path) {

		IFormatWriter w = writer(path);
		if(w == null)
			return "No Bio-Formats writer for\n" + path;
		{
			int type = imp.getProcessor() instanceof ColorProcessor ? FormatTools.UINT8
					: imp.getProcessor() instanceof ShortProcessor ? FormatTools.UINT16
							: imp.getProcessor() instanceof FloatProcessor ? FormatTools.FLOAT : FormatTools.UINT8;
			if(!w.isSupportedType(type))
				return w.getFormat() + " cannot store " + FormatTools.getPixelTypeString(type)
						+ " pixels.\n\nPlease choose another format (e.g. OME-TIFF) or convert the image.";
		}
		return null;
	}

	/** Files named like the split output of path (base_Z1_C1_T1.ext) that already exist. */
	static List<File> existingSplitFiles(String path) {

		List<File> l = new ArrayList<>();
		File f = new File(path);
		File dir = f.getAbsoluteFile().getParentFile();
		String name = f.getName();
		int dot = name.indexOf('.');
		String base = dot > 0 ? name.substring(0, dot) : name, ext = dot > 0 ? name.substring(dot) : "";
		Pattern p = Pattern.compile(Pattern.quote(base) + "(_Z\\d+)?(_C\\d+)?(_T\\d+)?" + Pattern.quote(ext));
		File[] files = dir.listFiles();
		if(files != null)
			for(File x : files)
				if(!x.getName().equals(name) && p.matcher(x.getName()).matches())
					l.add(x);
		return l;
	}

	private static boolean confirm(String msg) {

		return Ui.sync(() -> {
			MessageBox mb = new MessageBox(Ui.parent() != null ? Ui.parent() : new Shell(Ui.display()), SWT.ICON_WARNING | SWT.YES | SWT.NO);
			mb.setText("Bio-Formats Exporter (SWT)");
			mb.setMessage(msg);
			return mb.open() == SWT.YES;
		});
	}

	/* ---------- macros ---------- */

	static Options parseMacro(String macro) {

		Options o = new Options();
		o.path = Macro.getValue(macro, "save", null);
		if(o.path == null)
			o.path = Macro.getValue(macro, "outfile", null);
		o.compression = Macro.getValue(macro, "compression", null);
		String m = " " + macro + " ";
		o.saveRoi = has(m, "export");
		o.splitZ = has(m, "write_each_z_section");
		o.splitT = has(m, "write_each_timepoint");
		o.splitC = has(m, "write_each_channel");
		o.padded = has(m, "use");
		o.noLuts = has(m, "do_not_save_lookup_tables");
		return o;
	}

	private static boolean has(String m, String key) {

		return Pattern.compile("\\s" + Pattern.quote(key) + "(\\s|=)").matcher(m).find();
	}

	private static void record(Options o) {

		if(!Recorder.record)
			return;
		Recorder.recordPath("save", o.path);
		if(o.compression != null)
			Recorder.recordOption("compression", o.compression);
		if(o.saveRoi)
			Recorder.recordOption("export");
		if(o.splitZ)
			Recorder.recordOption("write_each_z_section");
		if(o.splitT)
			Recorder.recordOption("write_each_timepoint");
		if(o.splitC)
			Recorder.recordOption("write_each_channel");
		if(o.padded)
			Recorder.recordOption("use");
		if(o.noLuts)
			Recorder.recordOption("do_not_save_lookup_tables");
	}
}
