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
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Spinner;

import loci.common.Region;
import loci.formats.IFormatReader;
import loci.plugins.in.ImportProcess;

/** The crop rectangle (pixels) of each series. */
final class CropDialog {

	private CropDialog() {
	}

	static boolean show(ImportProcess process, List<Integer> series) {

		IFormatReader r = process.getReader();
		int n = series.size();
		Spinner[][] sp = new Spinner[n][4];
		int[][] sizes = new int[n][2];
		boolean ok = Dialog.show("Bio-Formats Crop Options", "The region to read (upper left corner, width and height in pixels):", c -> {
			c.setLayout(new GridLayout(1, false));
			for(int i = 0; i < n; i++) {
				int s = series.get(i);
				r.setSeries(s);
				int w = r.getSizeX(), h = r.getSizeY();
				sizes[i][0] = w;
				sizes[i][1] = h;
				Group g = new Group(c, SWT.NONE);
				g.setText(SeriesDialog.label(process, s) + "  (" + w + " x " + h + ")");
				g.setLayout(new GridLayout(8, false));
				g.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
				String[] names = {"X:", "Y:", "Width:", "Height:"};
				int[] values = {0, 0, w, h};
				int[] max = {w - 1, h - 1, w, h};
				for(int k = 0; k < 4; k++) {
					Label l = new Label(g, SWT.NONE);
					l.setText(names[k]);
					sp[i][k] = new Spinner(g, SWT.BORDER);
					sp[i][k].setValues(values[k], k < 2 ? 0 : 1, Math.max(1, max[k]), 0, 1, 100);
				}
			}
		}, () -> {
			for(int i = 0; i < n; i++) {
				int x = sp[i][0].getSelection(), y = sp[i][1].getSelection();
				int w = Math.min(sp[i][2].getSelection(), sizes[i][0] - x), h = Math.min(sp[i][3].getSelection(), sizes[i][1] - y);
				process.getOptions().setCropRegion(series.get(i), new Region(x, y, Math.max(1, w), Math.max(1, h)));
			}
			return true;
		});
		return ok;
	}
}
