dir = "/path/to/test/files/";
multi = dir + "multi&sizeX=400&sizeY=300&sizeZ=6&sizeC=3&sizeT=4&pixelType=uint16&series=4.fake";
rois = dir + "rois&sizeX=512&sizeY=512&sizeC=2&pixelType=uint8&rectangles=3&ellipses=2&polygons=1.fake";
rgb = dir + "rgb&sizeX=640&sizeY=480&sizeC=3&rgb=3&pixelType=uint8.fake";
function report(label) {
  n = nImages;
  for (i = 1; i <= n; i++) {
    selectImage(i);
    getDimensions(w, h, c, z, t);
    s = label + " | " + getTitle() + " | " + w + "x" + h + " c" + c + " z" + z + " t" + t + " bits" + bitDepth();
    if (is("composite")) { Stack.getDisplayMode(mode); s = s + " " + mode; }
    if (is("Virtual Stack")) s = s + " virtual";
    if (Overlay.size > 0) s = s + " overlay " + Overlay.size;
    print(s);
  }
  close("*");
}
run("Bio-Formats (SWT)...", "open=[" + multi + "] color_mode=Composite view=Hyperstack");
report("default series1");
run("Bio-Formats (SWT)...", "open=[" + multi + "] color_mode=Colorized view=Hyperstack series_2 series_4");
report("series 2+4");
run("Bio-Formats (SWT)...", "open=[" + multi + "] color_mode=Grayscale view=Hyperstack series_2 specify_range c_begin_2=1 c_end_2=2 c_step_2=1 z_begin_2=2 z_end_2=4 z_step_2=1 t_begin_2=1 t_end_2=4 t_step_2=2 crop x_coordinate_2=10 y_coordinate_2=20 width_2=200 height_2=100");
report("range+crop s2");
run("Bio-Formats (SWT)...", "open=[" + multi + "] view=Hyperstack split_channels");
report("split channels");
run("Bio-Formats (SWT)...", "open=[" + multi + "] view=Hyperstack use_virtual_stack");
report("virtual");
run("Bio-Formats (SWT)...", "open=[" + multi + "] view=[Standard ImageJ] stack_order=XYZTC");
report("standard XYZTC");
run("Bio-Formats (SWT)...", "open=[" + multi + "] view=Hyperstack open_all_series concatenate_series");
report("all+concat");
run("Bio-Formats (SWT)...", "open=[" + rgb + "] color_mode=Default view=Hyperstack");
report("rgb default");
run("Bio-Formats (SWT)...", "open=[" + rois + "] color_mode=Composite view=Hyperstack display_rois rois_import=[ROI manager]");
print("roi manager count " + roiManager("count"));
if (roiManager("count") > 0) { roiManager("select", 0); print("first roi type " + selectionType()); }
roiManager("reset");
report("rois manager");
run("Bio-Formats (SWT)...", "open=[" + rois + "] color_mode=Composite view=Hyperstack display_rois rois_import=Overlay");
report("rois overlay");
run("Bio-Formats (SWT)...", "open=[" + multi + "] view=[Metadata only] display_metadata display_ome-xml");
print("metadata only: images " + nImages);
print("MACROTEST DONE");
