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

import loci.formats.IFormatReader;
import loci.plugins.in.ImportProcess;
import loci.plugins.in.ImporterOptions;

/** The range (begin, end, step; 1-based) of the channels, Z slices and time points. */
final class RangeDialog {

	static final String[] DIMS = {"Channel", "Z", "T"};

	private RangeDialog() {
	}

	static boolean show(ImportProcess process, List<Integer> series) {

		IFormatReader r = process.getReader();
		ImporterOptions o = process.getOptions();
		int n = series.size();
		Spinner[][][] sp = new Spinner[n][3][3];
		boolean ok = Dialog.show("Bio-Formats Range Options", "The planes to read (first, last, every n-th):", c -> {
			c.setLayout(new GridLayout(1, false));
			for(int i = 0; i < n; i++) {
				int s = series.get(i);
				r.setSeries(s);
				int[] size = {r.getEffectiveSizeC(), r.getSizeZ(), r.getSizeT()};
				Group g = new Group(c, SWT.NONE);
				g.setText(SeriesDialog.label(process, s));
				g.setLayout(new GridLayout(7, false));
				g.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
				for(int d = 0; d < 3; d++) {
					Label l = new Label(g, SWT.NONE);
					l.setText(DIMS[d] + " (" + size[d] + "):");
					String[] names = {"from", "to", "step"};
					int[] values = {1, size[d], 1};
					for(int k = 0; k < 3; k++) {
						Label kl = new Label(g, SWT.NONE);
						kl.setText(names[k]);
						Spinner x = new Spinner(g, SWT.BORDER);
						x.setValues(values[k], 1, Math.max(1, size[d]), 0, 1, 10);
						x.setEnabled(size[d] > 1);
						sp[i][d][k] = x;
					}
				}
			}
		}, () -> {
			for(int i = 0; i < n; i++) {
				int s = series.get(i);
				for(int d = 0; d < 3; d++) {
					int b = sp[i][d][0].getSelection(), e = Math.max(b, sp[i][d][1].getSelection()), st = sp[i][d][2].getSelection();
					if(d == 0) {
						o.setCBegin(s, b - 1);
						o.setCEnd(s, e - 1);
						o.setCStep(s, st);
					} else if(d == 1) {
						o.setZBegin(s, b - 1);
						o.setZEnd(s, e - 1);
						o.setZStep(s, st);
					} else {
						o.setTBegin(s, b - 1);
						o.setTEnd(s, e - 1);
						o.setTStep(s, st);
					}
				}
			}
			return true;
		});
		return ok;
	}
}
