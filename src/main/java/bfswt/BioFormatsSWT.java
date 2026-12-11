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
package bfswt;

import java.lang.reflect.Method;

import ij.IJ;
import ij.plugin.PlugIn;

/**
 * SWT user interface for the Bio-Formats importer in SWTImageJ.
 * <p>
 * Bio-Formats (GPL) is not part of this plugin. This class does not reference any
 * Bio-Formats class: it looks for the library at runtime (bioformats_package.jar in the
 * plugins folder, e.g. plugins/jars) and only then loads the importer (bfswt.impl), which
 * uses the Bio-Formats API. If the library is missing, a dialog explains where to get it.
 * <p>
 * Arguments (plugins.config): "importer" (default), "url", "windowless", "exporter", "about".
 */
public class BioFormatsSWT implements PlugIn {

	public void run(String arg) {

		if(arg == null || arg.isEmpty())
			arg = "importer";
		if(arg.equals("exporter") && ij.WindowManager.getCurrentImage() == null) {
			IJ.noImage();
			return;
		}
		if(!Detector.isAvailable()) {
			/* Not found: explain, optionally install a downloaded jar */
			if(!NotFoundDialog.show() || !Detector.isAvailable())
				return;
		}
		if(arg.equals("about")) {
			AboutDialog.show();
			return;
		}
		try {
			/* Loaded through the plugin class loader, which also holds Bio-Formats */
			Class<?> c = IJ.getClassLoader().loadClass(arg.equals("exporter") ? "bfswt.impl.ExportUI" : "bfswt.impl.Importer");
			Object importer = c.getDeclaredConstructor().newInstance();
			Method m = c.getMethod("run", String.class);
			m.invoke(importer, arg);
		} catch(java.lang.reflect.InvocationTargetException e) {
			Throwable t = e.getCause() != null ? e.getCause() : e;
			IJ.handleException(t);
		} catch(Throwable t) {
			IJ.handleException(t);
		}
	}
}
