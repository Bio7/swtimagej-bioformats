# Bio-Formats (SWT): an SWT importer for SWTImageJ

An ImageJ plugin for SWTImageJ (and Bio7) with an SWT user interface for the
[Bio-Formats](https://www.openmicroscopy.org/bio-formats/) importer

**[User guide](docs/user-guide.md)** (installation, all dialogs with pictures, exporter, macros).

![Import options](docs/images/import_options.png)

**Bio-Formats is not included.** Bio-Formats is licensed under the GPL. The plugin looks for it
at runtime and, if it is missing, explains where to get it and can install a downloaded jar.

## Install

1. Download `Bio_Formats_SWT.jar` from the [Releases](https://github.com/Bio7/swtimagej-bioformats/releases),
   copy it into the ImageJ `plugins` folder and restart (or *Help > Refresh Menus*).
2. Bio-Formats: copy `bioformats_package.jar` (from <https://www.openmicroscopy.org/bio-formats/downloads/>)
   into `plugins/jars`. You can also skip this step: the first import shows a dialog with the download
   link and an **Install Downloaded Jar...** button that copies the jar into `plugins/jars`. It works
   without a restart.

Tested with Bio-Formats 8.4.0.

## Commands

| Menu | What it does |
|---|---|
| *File > Import > Bio-Formats (SWT)...* | File dialog, then the import options and the follow-up dialogs |
| *File > Import > Bio-Formats URL (SWT)...* | The same for a file on the internet (http/https) |
| *File > Import > Bio-Formats Windowless (SWT)...* | File dialog only; opens with the last options |
| *File > Save As > Bio-Formats Exporter (SWT)...* | Saves the current image in a format Bio-Formats can write (OME-TIFF, TIFF, OME-XML, ICS, AVI, APNG, JPEG, JPEG-2000, ...) |
| *Help > About Plugins > About Bio-Formats (SWT)...* | The found Bio-Formats version and jar, and the license note |

### Bio-Formats' own menus

The menus of the Bio-Formats plugin stay installed next to the SWT commands (ImageJ installs the
`plugins.config` of every plugin jar with "_" in its name). So the Bio-Formats features without an
SWT version remain available: the exporter (*File > Save As > OME-TIFF...*), the macro extensions
and the tools in *Plugins > Bio-Formats*. Macros with `run("Bio-Formats Importer", ...)` keep working.
After "Install Downloaded Jar..." both menus appear without a restart.

## The user interface (all SWT)

| Dialog / window | Function |
|---|---|
| Import options | All the importer options, in the same groups as the Bio-Formats dialog:<br>• Stack viewing: view with, stack order<br>• Dataset organization: group files, open files individually, swap dimensions, open all series, concatenate, stitch tiles<br>• Color options: color mode, autoscale<br>• Memory management: virtual stack, specify range, crop<br>• Split into separate windows: channels, focal planes, timepoints<br>• Metadata viewing: metadata, OME-XML, ROIs and their import mode<br>Below them, the Bio-Formats description of the option under the mouse, and a Help button. The options are saved, as in the Bio-Formats plugin. |
| File stitching | Edit the file pattern when "Group files with similar names" is on |
| Series | Choose the series, with a thumbnail of each (loaded in the background, stretched to its value range) |
| Dimension swapping | For each series, what the planes stored as Z, C and T really are |
| Range | First, last and step of the channels, Z slices and time points of each series |
| Crop | X, Y, width and height of each series |
| Custom colorization | The color of each channel (color mode "Custom") |
| Memory | If the data needs more memory than is free: open as a virtual stack, open anyway, or cancel |
| Original metadata | Table with filter, copy and save (txt/csv) |
| OME-XML | Tree (elements, attributes) and the XML text |

Reading, color modes, splitting, concatenating, virtual stacks, ROIs (ROI Manager or overlay) and
calibration come from Bio-Formats itself: the plugin drives Bio-Formats' own import pipeline
(`ImportProcess`, `ImagePlusReader`, `ROIHandler`). The AWT/Swing dialogs and windows of the
Bio-Formats plugin are replaced by SWT dialogs and windows.

**Not available:** the "Data Browser" view (an AWT window of the Bio-Formats plugin) and the Bio-Formats
upgrade check.

## Exporter

SWT file dialog with all formats Bio-Formats can write (OME-TIFF first), then an SWT options dialog:
compression type, export ROIs, do not save lookup tables, write each Z section / timepoint / channel to a
separate file, zero padding. These are the options of the Bio-Formats exporter. Formats with one plane per file (e.g. JPEG) get
one file per plane. Existing split files are replaced after a question.

The file is written with the Bio-Formats writers and OME metadata:
* dimensions (XYCZT), 8/16/32-bit and RGB
* calibration (pixel size, Z step, frame interval)
* channel colors of composite images
* ROIs (ROI Manager or overlay)
* BigTIFF for TIFF files over 3.5 GB

Split file names are `name_Z0_C1_T2.ext` (0-based, as the Bio-Formats exporter).

Format notes:
* **DICOM:** one timepoint per file (a limit of the Bio-Formats DICOM writer), so time series are written
  as `name_T0.dcm`, `name_T1.dcm`, ... 8/16-bit and RGB; no 32-bit float.
* **DICOM, pixel size:** the Bio-Formats DICOM writer needs a pixel size (otherwise
  `NullPointerException ... "physicalX" is null` for large or multi-plane images). Without a spatial
  calibration the exporter stores 1 µm per pixel and notes it in the Log window.
* **DICOM, reading:** the Bio-Formats DICOM writer gives every file series number 1, and the DICOM reader
  groups all DICOM files of a folder with the same series number into one dataset. Unrelated files in one
  folder then fail to open. The SWT importer then reads the file alone ("Open files individually") and notes
  this in the Log window.
* **CellH5 (.ch5):** 8/16-bit; RGB is written as three channels; no 32-bit float.
* **Compression:** JPEG only for 8-bit and RGB images (the dialog offers only usable types).
* **ROIs** are exported only if there is an overlay or the ROI Manager has ROIs; if Bio-Formats cannot
  export them, the image is saved without them (note in the Log window).
* **Errors:** a partial file is deleted; the full error with the image and options goes to the Log window.

**Why not the Bio-Formats exporter itself:** its class `loci.plugins.out.Exporter` passes the ImageJ
window to a Swing file chooser as an AWT component. In SWTImageJ `ij.ImageJ` is no AWT component, so the
JVM rejects the class (`VerifyError`). Bio-Formats' own *File > Save As > OME-TIFF...* therefore does not
work in SWTImageJ; use *Bio-Formats Exporter (SWT)...*.

```
run("Bio-Formats Exporter (SWT)...", "save=[/path/image.ome.tif] compression=LZW export");
run("Bio-Formats Exporter (SWT)...", "save=[/path/image.ome.tif] compression=Uncompressed write_each_channel use");
```
Keywords (as recorded by the Bio-Formats exporter): `save`, `compression`, `export` (ROIs),
`write_each_z_section`, `write_each_timepoint`, `write_each_channel`, `use` (zero padding),
`do_not_save_lookup_tables`.

## Macros

The same keywords as the Bio-Formats importer. A checkbox keyword missing from the options means
"off", as in ImageJ. Choices that are not given keep their saved values, as in the Bio-Formats plugin.

```
run("Bio-Formats (SWT)...", "open=[/path/file.czi] color_mode=Composite view=Hyperstack stack_order=XYCZT");
run("Bio-Formats (SWT)...", "open=[/path/file.lif] series_2 series_4 autoscale");
run("Bio-Formats (SWT)...", "open=[/path/file.nd2] specify_range c_begin_1=1 c_end_1=2 c_step_1=1 z_begin_1=5 z_end_1=20 z_step_1=1 t_begin_1=1 t_end_1=10 t_step_1=2");
run("Bio-Formats (SWT)...", "open=[/path/file.tif] crop x_coordinate_1=100 y_coordinate_1=100 width_1=512 height_1=512");
run("Bio-Formats (SWT)...", "open=[/path/file.ome.tif] display_rois rois_import=[ROI manager] use_virtual_stack split_channels");
```

Keywords:
* `open`, `color_mode`, `view`, `stack_order`, `rois_import`
* `autoscale`, `concatenate_series`, `crop`, `group_files`, `open_files`, `open_all_series`
* `display_metadata`, `display_ome-xml`, `display_rois`, `specify_range`
* `split_channels`, `split_focal`, `split_timepoints`, `swap_dimensions`, `use_virtual_stack`, `stitch_tiles`
* Per series: `series_N`, `c|z|t_begin_N`, `c|z|t_end_N`, `c|z|t_step_N`, `x_coordinate_N`, `y_coordinate_N`, `width_N`, `height_N`

An interactive import is recorded with these keywords (*Plugins > Macros > Record...*).

## Structure and license

* `bfswt.BioFormatsSWT`, `Detector`, `NotFoundDialog`, `AboutDialog`, `Ui` don't use any Bio-Formats
  class. They compile and run without Bio-Formats, check for it (`loci.plugins.in.ImportProcess`
  through the plugin class loader), and only then load the importer by reflection.
* `bfswt.impl.*` is the importer. It is compiled against the Bio-Formats API (`bioformats_package.jar`)
  but contains no Bio-Formats code.
* **License: Eclipse Public License 2.0** (`LICENSE`, `SPDX-License-Identifier: EPL-2.0` in every
  source file), like Bio7 and SWTImageJ. The plugin is distributed separately (this repository and its
  releases), not as part of SWTImageJ or Bio7.
* Bio-Formats (GPL) is not shipped with it: the user downloads and installs it separately (download
  link and "Install Downloaded Jar..." in the plugin). The EPL-2.0 plugin contains no Bio-Formats
  code; it only calls it at runtime if it is installed.
* This plugin is not affiliated with or endorsed by the Open Microscopy Environment (OME), the
  developers of Bio-Formats. "Bio-Formats" is used only to name the library the plugin works with.

## Build

Maven and a JDK 21 or newer. Two jars are needed for compiling only (neither is packaged):

* `lib/org.eclipse.swt.imagej.jar`: the SWTImageJ bundle jar (folder `plugins` of an SWTImageJ
  installation: `org.eclipse.swt.imagej_<version>.jar`, renamed)
* `lib/bioformats_package.jar`: Bio-Formats (<https://www.openmicroscopy.org/bio-formats/downloads/>)

```
mvn package
```

The plugin is `target/Bio_Formats_SWT.jar`. Other locations of the two jars:
`mvn package -Dswtimagej.jar=/path/to/org.eclipse.swt.imagej.jar -Dbioformats.jar=/path/to/bioformats_package.jar`.
Copied into SWTImageJ at the same time: `mvn package -Dswtimagej.plugins=/path/to/SWTImageJ/plugins`.

The GitHub workflow builds the plugin on every push (against SWTImageJ from source and Bio-Formats
8.4.0) and checks that the classes of `bfswt` reference no Bio-Formats class. A tag of the version
in `pom.xml` (`git tag v1.0.0 && git push origin v1.0.0`) publishes a release with the jar.

The tests in `tests/` are run by hand (SWTImageJ with the plugin and Bio-Formats).

## Tested (macOS, SWTImageJ 1.54u10, Java 25, Bio-Formats 8.4.0)

Test data: Bio-Formats "fake" files (multi-series 16-bit, RGB, with ROIs).

* **`tests/macrotest.ijm`** (macro keywords, result in `tests/macrotest_result_macos.txt`):
  * series selection; color modes; range and crop together (200×100, c2 z3 t2)
  * split channels; virtual stack; Standard ImageJ with XYZTC; open all series plus concatenate (t16); RGB
  * ROIs into the ROI Manager (6) and as an overlay (6); "Metadata only" (no image)
* **`tests/GuiTest.java`** (the SWT dialogs driven like a user; it saves a picture of each dialog into
  the folder given as argument, the pictures in `docs/images` come from it):
  * Import options → Series (2 and 3) → Swap (Z↔T) → Range (channels from 2) → Crop (250×150) → Custom colors → Metadata → OME-XML
  * Result: series 2 as 250×150, c2 z4 t6 (swapped), series 3 unchanged, custom LUTs
* **`tests/exporttest.ijm`** (exporter, result in `tests/exporttest_result_macos.txt`):
  * OME-TIFF with LZW, reopened: same dimensions, pixel values, calibration (0.25 µm) and channel colors
  * split channels (3 files), again with existing files
  * 6 ROIs exported and reimported; RGB; 32-bit float as ICS; JPEG stack into one file per plane
* **`tests/FormatMatrix.java`:** 8/16/32-bit, RGB, stack and hyperstack exported as DICOM and CellH5, then
  reopened: dimensions and pixel values match; 32-bit float is refused with a message.
* **`tests/ExportGuiTest.java`:** the export options dialog (`docs/images/export_options.png`).
* **`tests/NoBfTest.java`:** without Bio-Formats the "not found" dialog appears and nothing is imported.
* **`tests/InstallTest.java`:** a wrong jar is rejected. The jar is installed into `plugins/jars` with its name and found without a restart; the Bio-Formats menus and the SWT commands are both there, and the next import works.

**Not tested:**
* Windows and Linux
* inside Bio7
* the native file dialogs and the URL import
* the macro recorder
* real microscopy files (CZI, LIF, ND2, ...)
* the memory dialog
