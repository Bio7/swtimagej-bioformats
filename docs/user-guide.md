# Bio-Formats (SWT): user guide

Bio-Formats (SWT) opens and saves microscopy images in SWTImageJ with
[Bio-Formats](https://www.openmicroscopy.org/bio-formats/) (more than 160 file formats: CZI, LIF,
ND2, OME-TIFF, DICOM, ...). All dialogs are SWT dialogs; reading and writing is done by Bio-Formats
itself.

* [Installation](#installation)
* [Opening an image](#opening-an-image)
* [The import options](#the-import-options)
* [The follow-up dialogs](#the-follow-up-dialogs)
* [Metadata](#metadata)
* [Saving an image (exporter)](#saving-an-image-exporter)
* [Macros](#macros)
* [Problems](#problems)

## Installation

1. Download `Bio_Formats_SWT.jar` from the
   [Releases](https://github.com/Bio7/swtimagej-bioformats/releases) and copy it into the `plugins`
   folder of SWTImageJ. Restart SWTImageJ (or *Help > Refresh Menus*).
2. Install Bio-Formats. It is licensed under the GPL and therefore not included: download
   `bioformats_package.jar` from <https://www.openmicroscopy.org/bio-formats/downloads/> and copy it
   into `plugins/jars`.

You can also skip step 2: the first import without Bio-Formats shows this dialog.
**Open Download Page** opens the download page, **Install Downloaded Jar...** copies the downloaded
jar into `plugins/jars`. It works without a restart.

![Bio-Formats was not found](images/not_found.png)

*Help > About Plugins > About Bio-Formats (SWT)...* shows the Bio-Formats version and the jar it was
loaded from.

## Opening an image

| Menu | What it does |
|---|---|
| *File > Import > Bio-Formats (SWT)...* | File dialog, then the import options and the follow-up dialogs |
| *File > Import > Bio-Formats URL (SWT)...* | The same for a file on the internet (http/https) |
| *File > Import > Bio-Formats Windowless (SWT)...* | File dialog only; opens with the last options |

The menus of the Bio-Formats plugin itself stay available (for example the tools in
*Plugins > Bio-Formats*), and macros with `run("Bio-Formats Importer", ...)` keep working.

## The import options

![Import options](images/import_options.png)

The options are the ones of the Bio-Formats importer, in the same groups:

* **Stack viewing:** how the image is shown (*Hyperstack*, *Standard ImageJ*, *Metadata only*) and the
  stack order.
* **Dataset organization:** group files with similar names, open files individually, swap dimensions,
  open all series, concatenate series, stitch tiles.
* **Color options:** color mode (*Default*, *Composite*, *Colorized*, *Grayscale*, *Custom*) and
  autoscale.
* **Memory management:** virtual stack (planes are read when shown), a range of planes, crop on import.
* **Split into separate windows:** channels, focal planes, timepoints.
* **Metadata viewing:** show the original metadata, the OME-XML metadata and the ROIs (into the
  ROI Manager or as an overlay).

**Information** shows the Bio-Formats description of the option under the mouse; **Help** opens the
Bio-Formats documentation. The options are saved for the next import.

## The follow-up dialogs

Depending on the file and the options, more dialogs follow.

**Series:** files with several series (e.g. positions or wells) show a thumbnail of each series.
Choose the series to open.

![Series](images/series.png)

**Dimension swapping** (*Swap dimensions*): what the planes stored along Z, C and T really are, for
each series.

![Dimension swapping](images/swap.png)

**Range** (*Specify range for each series*): the first and last channel, Z slice and timepoint, and
a step, for each series.

![Range](images/range.png)

**Crop** (*Crop on import*): the region to read (upper left corner, width, height), for each series.

![Crop](images/crop.png)

**Custom colorization** (color mode *Custom*): click a channel to choose its color.

![Custom colorization](images/colors.png)

If the image needs more memory than is free, a dialog offers to open it as a virtual stack, to open
it anyway or to cancel.

The result is an ImageJ (hyper)stack with the calibration of the file:

![The opened image](images/image.png)

## Metadata

**Original metadata** (*Display metadata*): all key/value pairs of the file. **Filter** searches
keys and values; **Copy** and **Save As...** (txt, csv) export the table.

![Original metadata](images/metadata.png)

**OME-XML** (*Display OME-XML metadata*): the OME metadata as a tree (elements and attributes) and
as XML text.

![OME-XML metadata](images/ome_xml.png)

## Saving an image (exporter)

*File > Save As > Bio-Formats Exporter (SWT)...* saves the current image in a format Bio-Formats can
write: OME-TIFF, TIFF, OME-XML, ICS, AVI, APNG, JPEG, JPEG-2000, DICOM, CellH5 and more. First a file
dialog (OME-TIFF first), then the options:

![Export options](images/export_options.png)

* **Compression type:** the compressions the format offers (JPEG only for 8-bit and RGB images).
* **Export ROIs:** the ROIs of the overlay or the ROI Manager.
* **Do not save lookup tables.**
* **Multiple files:** each Z section, timepoint or channel into a separate file
  (`name_Z0_C1_T2.ext`), optionally with zero padding.

The file contains the dimensions, the calibration (pixel size, Z step, frame interval), the channel
colors of composite images and the ROIs. TIFF files over 3.5 GB are written as BigTIFF. Formats
with one plane per file (e.g. JPEG) get one file per plane.

Bio-Formats' own *File > Save As > OME-TIFF...* doesn't work in SWTImageJ (it needs an AWT
window); use the SWT exporter.

## Macros

The importer understands the keywords of the Bio-Formats importer, the exporter those of the
Bio-Formats exporter. Interactive imports and exports are recorded (*Plugins > Macros > Record...*).

```
run("Bio-Formats (SWT)...", "open=[/path/file.czi] color_mode=Composite view=Hyperstack stack_order=XYCZT");
run("Bio-Formats (SWT)...", "open=[/path/file.lif] series_2 series_4 autoscale");
run("Bio-Formats (SWT)...", "open=[/path/file.tif] crop x_coordinate_1=100 y_coordinate_1=100 width_1=512 height_1=512");
run("Bio-Formats Exporter (SWT)...", "save=[/path/image.ome.tif] compression=LZW export");
```

All keywords: [README, section Macros](../README.md#macros).

## Problems

* **"Bio-Formats was not found":** `bioformats_package.jar` is not in `plugins/jars` (see
  [Installation](#installation)).
* **A file opens in a different way than expected:** check the saved options of the last import
  (*Windowless* uses them without asking).
* **DICOM:** Bio-Formats writes one timepoint per file and needs a pixel size (the exporter stores
  1 µm per pixel if the image has no calibration and notes it in the Log window). DICOM files of
  different images in one folder may be grouped by Bio-Formats; the importer then reads the file
  alone and notes it in the Log window.
* **Errors** while exporting: the partial file is deleted, and the full error with the image and the
  options is written to the Log window.
* **Not available:** the "Data Browser" view of the Bio-Formats plugin (an AWT window) and the
  Bio-Formats upgrade check.
