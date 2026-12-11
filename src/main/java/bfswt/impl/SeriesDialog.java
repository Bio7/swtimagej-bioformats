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

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;

import bfswt.Ui;
import loci.formats.FileStitcher;
import loci.formats.IFormatReader;
import loci.formats.ImageReader;
import loci.formats.gui.BufferedImageReader;
import loci.plugins.in.ImportProcess;
import loci.plugins.in.ImporterOptions;

/** Selects the series to open, with a thumbnail of each (loaded in the background). */
final class SeriesDialog {

	static final int THUMB = 96;

	private SeriesDialog() {
	}

	static boolean show(ImportProcess process) {

		ImporterOptions o = process.getOptions();
		int n = process.getSeriesCount();
		Button[] boxes = new Button[n];
		Label[] thumbs = new Label[n];
		boolean[] closed = {false};
		boolean ok = Dialog.show("Bio-Formats Series Options", "Select the series to open (" + n + " series):", c -> {
			c.setLayout(new GridLayout(1, false));
			ScrolledComposite sc = new ScrolledComposite(c, SWT.V_SCROLL | SWT.BORDER);
			GridData gd = new GridData(SWT.FILL, SWT.FILL, true, true);
			gd.heightHint = Math.min(n, 5) * (THUMB + 12);
			gd.widthHint = 520;
			sc.setLayoutData(gd);
			Composite list = new Composite(sc, SWT.NONE);
			list.setLayout(new GridLayout(2, false));
			for(int s = 0; s < n; s++) {
				thumbs[s] = new Label(list, SWT.CENTER);
				GridData tgd = new GridData(SWT.CENTER, SWT.CENTER, false, false);
				tgd.widthHint = THUMB;
				tgd.heightHint = THUMB;
				thumbs[s].setLayoutData(tgd);
				boxes[s] = new Button(list, SWT.CHECK);
				boxes[s].setText(label(process, s));
				boxes[s].setSelection(o.isSeriesOn(s));
				boxes[s].setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
			}
			sc.setContent(list);
			sc.setExpandHorizontal(true);
			sc.setExpandVertical(true);
			sc.setMinSize(list.computeSize(SWT.DEFAULT, SWT.DEFAULT));
			Composite b = new Composite(c, SWT.NONE);
			b.setLayout(new GridLayout(2, false));
			Button all = new Button(b, SWT.PUSH);
			all.setText("Select All");
			all.addListener(SWT.Selection, e -> {
				for(Button x : boxes)
					x.setSelection(true);
			});
			Button none = new Button(b, SWT.PUSH);
			none.setText("Deselect All");
			none.addListener(SWT.Selection, e -> {
				for(Button x : boxes)
					x.setSelection(false);
			});
			c.addListener(SWT.Dispose, e -> closed[0] = true);
			loadThumbs(o, thumbs, closed);
		}, () -> {
			boolean any = false;
			for(Button x : boxes)
				any |= x.getSelection();
			if(!any) {
				org.eclipse.swt.widgets.MessageBox mb = new org.eclipse.swt.widgets.MessageBox(boxes[0].getShell(), SWT.ICON_WARNING | SWT.OK);
				mb.setMessage("Select at least one series.");
				mb.open();
				return false;
			}
			for(int s = 0; s < n; s++)
				o.setSeriesOn(s, boxes[s].getSelection());
			return true;
		});
		closed[0] = true;
		return ok;
	}

	/** Reads the thumbnails with a separate reader in a background thread. */
	private static void loadThumbs(ImporterOptions o, Label[] thumbs, boolean[] closed) {

		Thread t = new Thread(() -> {
			IFormatReader base = o.isGroupFiles() ? new FileStitcher(new ImageReader(), o.isUsingPatternIds()) : new ImageReader();
			try (BufferedImageReader r = new BufferedImageReader(base)) {
				r.setId(o.getId());
				for(int s = 0; s < thumbs.length && !closed[0]; s++) {
					r.setSeries(s);
					BufferedImage bi = r.openThumbImage(r.getImageCount() / 2);
					ImageData data = toImageData(bi, THUMB);
					int index = s;
					Ui.async(() -> {
						Label l = thumbs[index];
						if(l.isDisposed())
							return;
						Image img = new Image(l.getDisplay(), data);
						l.setImage(img);
						l.addListener(SWT.Dispose, e -> img.dispose());
					});
				}
			} catch(Throwable e) {
				/* no thumbnails */
			}
		}, "Bio-Formats thumbnails");
		t.setDaemon(true);
		t.start();
	}

	/** The series label of Bio-Formats without the macro marker ("Series_1: ..." -> "Series 1: ..."). */
	static String label(ImportProcess process, int s) {

		String l = process.getSeriesLabel(s);
		return l != null && l.startsWith("Series_") ? "Series " + l.substring(7) : l;
	}

	/**
	 * A thumbnail of any pixel type (8/16/32-bit, float, 1 to n bands) scaled into a size x size
	 * box as SWT image data. Each band is stretched to its minimum and maximum (as the display
	 * range of an autoscaled image), so 16-bit data with small values is not black.
	 */
	static ImageData toImageData(BufferedImage bi, int size) {

		java.awt.image.Raster r = bi.getRaster();
		int bw = r.getWidth(), bh = r.getHeight(), nb = Math.min(3, r.getNumBands());
		double[] min = new double[nb], max = new double[nb];
		java.util.Arrays.fill(min, Double.MAX_VALUE);
		java.util.Arrays.fill(max, -Double.MAX_VALUE);
		double[] px = new double[r.getNumBands()];
		for(int y = 0; y < bh; y++)
			for(int x = 0; x < bw; x++) {
				r.getPixel(x, y, px);
				for(int b = 0; b < nb; b++) {
					min[b] = Math.min(min[b], px[b]);
					max[b] = Math.max(max[b], px[b]);
				}
			}
		BufferedImage scaled = new BufferedImage(bw, bh, BufferedImage.TYPE_INT_RGB);
		for(int y = 0; y < bh; y++)
			for(int x = 0; x < bw; x++) {
				r.getPixel(x, y, px);
				int[] c = new int[3];
				for(int b = 0; b < nb; b++) {
					double range = max[b] - min[b];
					c[b] = range > 0 ? (int)Math.round(255 * (px[b] - min[b]) / range) : (max[b] > 0 ? 255 : 0);
				}
				if(nb == 1)
					c[1] = c[2] = c[0];
				scaled.setRGB(x, y, (c[0] << 16) | (c[1] << 8) | c[2]);
			}
		double f = Math.min(1.0, (double)size / Math.max(bw, bh));
		int w = Math.max(1, (int)Math.round(bw * f)), h = Math.max(1, (int)Math.round(bh * f));
		BufferedImage rgb = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = rgb.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(scaled, 0, 0, w, h, null);
		g.dispose();
		ImageData data = new ImageData(w, h, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
		int[] row = new int[w];
		for(int y = 0; y < h; y++) {
			rgb.getRGB(0, y, w, 1, row, 0, w);
			data.setPixels(0, y, w, row, 0);
		}
		return data;
	}
}
