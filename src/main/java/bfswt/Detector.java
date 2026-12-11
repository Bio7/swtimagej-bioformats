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

import java.io.File;
import java.util.zip.ZipFile;

import ij.IJ;

/** Finds Bio-Formats at runtime (no compile-time dependency). */
public final class Detector {

	/** Class of the Bio-Formats ImageJ importer API used by bfswt.impl */
	static final String PROBE = "loci.plugins.in.ImportProcess";
	public static final String DOWNLOAD_URL = "https://www.openmicroscopy.org/bio-formats/downloads/";
	public static final String DOCS_URL = "https://bio-formats.readthedocs.io/en/stable/users/imagej/";
	public static final String JAR_NAME = "bioformats_package.jar";

	private Detector() {
	}

	/** True if the Bio-Formats importer classes can be loaded. */
	public static boolean isAvailable() {

		try {
			IJ.getClassLoader().loadClass(PROBE);
			return true;
		} catch(Throwable e) {
			return false;
		}
	}

	/** The Bio-Formats version (loci.formats.FormatTools.VERSION), or null. */
	public static String getVersion() {

		try {
			Class<?> c = IJ.getClassLoader().loadClass("loci.formats.FormatTools");
			return String.valueOf(c.getField("VERSION").get(null));
		} catch(Throwable e) {
			return null;
		}
	}

	/** The jar or folder the Bio-Formats classes were loaded from, or null. */
	public static String getLocation() {

		try {
			Class<?> c = IJ.getClassLoader().loadClass(PROBE);
			java.security.CodeSource cs = c.getProtectionDomain().getCodeSource();
			if(cs != null && cs.getLocation() != null)
				return new File(cs.getLocation().toURI()).getPath();
		} catch(Throwable e) {
		}
		return null;
	}

	/** The folder for library jars: <plugins>/jars. */
	public static File getJarsFolder() {

		String plugins = IJ.getDirectory("plugins");
		if(plugins == null)
			return null;
		return new File(plugins, "jars");
	}

	/** True if the file is a jar with the Bio-Formats importer. */
	public static boolean isBioFormatsJar(File f) {

		try (ZipFile z = new ZipFile(f)) {
			return z.getEntry(PROBE.replace('.', '/') + ".class") != null;
		} catch(Exception e) {
			return false;
		}
	}
}
