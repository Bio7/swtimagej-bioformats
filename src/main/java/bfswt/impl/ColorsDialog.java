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

import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.ColorDialog;
import org.eclipse.swt.widgets.Group;

import loci.formats.IFormatReader;
import loci.plugins.in.ImportProcess;
import loci.plugins.in.ImporterOptions;

/** Color mode "Custom": the color of each channel. */
final class ColorsDialog {

	private ColorsDialog() {
	}

	static boolean show(ImportProcess process, List<Integer> series) {

		IFormatReader r = process.getReader();
		ImporterOptions o = process.getOptions();
		int n = series.size();
		RGB[][] colors = new RGB[n][];
		boolean ok = Dialog.show("Bio-Formats Custom Colorization", "The color of each channel (click to change):", c -> {
			c.setLayout(new GridLayout(1, false));
			for(int i = 0; i < n; i++) {
				int s = series.get(i);
				r.setSeries(s);
				int nc = r.getEffectiveSizeC();
				colors[i] = new RGB[nc];
				Group g = new Group(c, SWT.NONE);
				g.setText(SeriesDialog.label(process, s));
				g.setLayout(new GridLayout(Math.min(nc, 4), false));
				g.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
				for(int ch = 0; ch < nc; ch++) {
					java.awt.Color ac = o.getCustomColor(s, ch);
					if(ac == null)
						ac = o.getDefaultCustomColor(ch);
					colors[i][ch] = new RGB(ac.getRed(), ac.getGreen(), ac.getBlue());
					Button b = new Button(g, SWT.PUSH);
					b.setText("Channel " + (ch + 1));
					int ii = i, cc = ch;
					setSwatch(b, colors[i][ch]);
					b.addListener(SWT.Selection, e -> {
						ColorDialog cd = new ColorDialog(b.getShell());
						cd.setRGB(colors[ii][cc]);
						RGB rgb = cd.open();
						if(rgb != null) {
							colors[ii][cc] = rgb;
							setSwatch(b, rgb);
						}
					});
				}
			}
		}, () -> {
			for(int i = 0; i < n; i++)
				for(int ch = 0; ch < colors[i].length; ch++)
					o.setCustomColor(series.get(i), ch, new java.awt.Color(colors[i][ch].red, colors[i][ch].green, colors[i][ch].blue));
			return true;
		});
		return ok;
	}

	private static void setSwatch(Button b, RGB rgb) {

		Image old = b.getImage();
		Image img = new Image(b.getDisplay(), 16, 16);
		GC gc = new GC(img);
		Color col = new Color(rgb);
		gc.setBackground(col);
		gc.fillRectangle(0, 0, 16, 16);
		gc.dispose();
		b.setImage(img);
		if(old != null)
			old.dispose();
		else
			b.addListener(SWT.Dispose, e -> {
				if(b.getImage() != null)
					b.getImage().dispose();
			});
	}
}
