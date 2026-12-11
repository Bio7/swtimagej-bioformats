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
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.MessageBox;

import loci.formats.IFormatReader;
import loci.plugins.in.ImportProcess;

/**
 * Swap dimensions: for each series, which dimension the planes stored along Z, C and T of the
 * file really are (e.g. a time series that the file stores as Z).
 */
final class SwapDialog {

	static final String[] DIMS = {"Z", "C", "T"};

	private SwapDialog() {
	}

	static boolean show(ImportProcess process, List<Integer> series) {

		IFormatReader r = process.getDimensionSwapper();
		int n = series.size();
		Combo[][] combos = new Combo[n][3];
		String[] orders = new String[n];
		boolean ok = Dialog.show("Bio-Formats Dimension Swapping Options", "The file stores the planes along Z, C and T as listed on the left. Choose what each of them is:", c -> {
			c.setLayout(new GridLayout(1, false));
			for(int i = 0; i < n; i++) {
				int s = series.get(i);
				r.setSeries(s);
				orders[i] = r.getDimensionOrder();
				int[] size = {r.getSizeZ(), r.getSizeC(), r.getSizeT()};
				Group g = new Group(c, SWT.NONE);
				g.setText(SeriesDialog.label(process, s));
				g.setLayout(new GridLayout(3, false));
				g.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
				for(int d = 0; d < 3; d++) {
					Label l = new Label(g, SWT.NONE);
					l.setText(DIMS[d] + " in the file (" + size[d] + "):");
					Label arrow = new Label(g, SWT.NONE);
					arrow.setText("is");
					combos[i][d] = new Combo(g, SWT.READ_ONLY);
					combos[i][d].setItems(DIMS);
					combos[i][d].select(d);
				}
			}
		}, () -> {
			for(int i = 0; i < n; i++) {
				String z = combos[i][0].getText(), ch = combos[i][1].getText(), t = combos[i][2].getText();
				if(z.equals(ch) || z.equals(t) || ch.equals(t)) {
					MessageBox mb = new MessageBox(combos[i][0].getShell(), SWT.ICON_WARNING | SWT.OK);
					mb.setMessage("Z, C and T must each be chosen once (" + SeriesDialog.label(process, series.get(i)) + ").");
					mb.open();
					return false;
				}
			}
			for(int i = 0; i < n; i++) {
				/* Rename the letters of the stored order: the dimension swapper then reads
				   the sizes of the renamed axes (e.g. XYZCT with Z->T, T->Z gives XYTCZ) */
				StringBuilder sb = new StringBuilder();
				for(char ch : orders[i].toCharArray()) {
					int d = "ZCT".indexOf(ch);
					sb.append(d < 0 ? ch : combos[i][d].getText().charAt(0));
				}
				process.getOptions().setInputOrder(series.get(i), sb.toString());
			}
			return true;
		});
		return ok;
	}
}
