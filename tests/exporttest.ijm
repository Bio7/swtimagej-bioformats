function info(label) {
  getDimensions(w, h, c, z, t);
  s = label + " | " + w + "x" + h + " c" + c + " z" + z + " t" + t + " bits" + bitDepth();
  if (Overlay.size > 0) s = s + " overlay " + Overlay.size;
  if (is("composite")) { Stack.getDisplayMode(m); s = s + " " + m; }
  print(s);
}
function files(label) {
  l = getFileList("/path/to/output/out/"); n = 0; names = "";
  for (i = 0; i < l.length; i++) { n++; if (n <= 3) names = names + l[i] + " "; }
  print(label + " | files " + n + ": " + names);
}
run("Bio-Formats (SWT)...", "open=[/path/to/test/files/multi&sizeX=400&sizeY=300&sizeZ=6&sizeC=3&sizeT=4&pixelType=uint16&series=4.fake] color_mode=Composite view=Hyperstack");
id = getImageID();
run("Properties...", "pixel_width=0.25 pixel_height=0.25 voxel_depth=1.5 unit=micron");
setSlice(40); print("pixel orig " + getPixel(123, 45));
run("Bio-Formats Exporter (SWT)...", "save=[/path/to/output/out/a.ome.tif] compression=LZW");
close("*");
run("Bio-Formats (SWT)...", "open=[/path/to/output/out/a.ome.tif] color_mode=Composite view=Hyperstack");
info("reopen ome.tif LZW");
getVoxelSize(pw, ph, pd, unit); Stack.setChannel(2); getMinAndMax(mn, mx); getLut(r, g, b);
print("calib " + pw + " " + unit + " | ch2 lut max " + r[255] + "," + g[255] + "," + b[255]);
setSlice(40); print("pixel " + getPixel(123, 45));
close("*");
run("Bio-Formats (SWT)...", "open=[/path/to/test/files/multi&sizeX=400&sizeY=300&sizeZ=6&sizeC=3&sizeT=4&pixelType=uint16&series=4.fake] color_mode=Composite view=Hyperstack");
run("Bio-Formats Exporter (SWT)...", "save=[/path/to/output/out/b.ome.tif] compression=Uncompressed write_each_channel");
files("split channels");
run("Bio-Formats Exporter (SWT)...", "save=[/path/to/output/out/b.ome.tif] compression=Uncompressed write_each_channel");
files("split channels again (overwrite)");
close("*");
run("Bio-Formats (SWT)...", "open=[/path/to/output/out/b_C0.ome.tif] color_mode=Default view=Hyperstack");
info("reopen b_C0");
close("*");
run("Bio-Formats (SWT)...", "open=[/path/to/test/files/rois&sizeX=512&sizeY=512&sizeC=2&pixelType=uint8&rectangles=3&ellipses=2&polygons=1.fake] color_mode=Composite view=Hyperstack display_rois rois_import=[ROI manager]");
roiManager("reset");
run("Bio-Formats (SWT)...", "open=[/path/to/test/files/rois&sizeX=512&sizeY=512&sizeC=2&pixelType=uint8&rectangles=3&ellipses=2&polygons=1.fake] color_mode=Composite view=Hyperstack display_rois rois_import=[ROI manager]");
print("rois before export " + roiManager("count"));
run("Bio-Formats Exporter (SWT)...", "save=[/path/to/output/out/r.ome.tif] export compression=Uncompressed");
close("*"); roiManager("reset");
run("Bio-Formats (SWT)...", "open=[/path/to/output/out/r.ome.tif] color_mode=Composite view=Hyperstack display_rois rois_import=[ROI manager]");
print("rois after reimport " + roiManager("count"));
close("*"); roiManager("reset");
newImage("rgb", "RGB ramp", 64, 48, 1);
run("Bio-Formats Exporter (SWT)...", "save=[/path/to/output/out/rgb.ome.tif] compression=Uncompressed");
close("*");
run("Bio-Formats (SWT)...", "open=[/path/to/output/out/rgb.ome.tif] color_mode=Default view=Hyperstack");
info("reopen rgb");
close("*");
newImage("f", "32-bit ramp", 64, 48, 2);
run("Bio-Formats Exporter (SWT)...", "save=[/path/to/output/out/f.ics]");
close("*");
run("Bio-Formats (SWT)...", "open=[/path/to/output/out/f.ics] color_mode=Default view=Hyperstack");
info("reopen float ics");
close("*");
newImage("png", "16-bit ramp", 64, 48, 1, 2, 3);
run("Bio-Formats Exporter (SWT)...", "save=[/path/to/output/out/p.png]");
l = getFileList("/path/to/output/out/"); n = 0; for (i = 0; i < l.length; i++) if (endsWith(l[i], ".png")) n++;
print("png planes " + n);
close("*");
print("EXPORTTEST DONE");
newImage("q", "8-bit ramp", 64, 48, 1, 2, 3);
run("Bio-Formats Exporter (SWT)...", "save=[/path/to/output/out2/q.jpg]");
l = getFileList("/path/to/output/out2/"); s = ""; for (i = 0; i < l.length; i++) s = s + l[i] + " ";
print("jpeg files " + l.length + ": " + s);
close("*");
run("Bio-Formats (SWT)...", "open=[/path/to/output/out2/q_Z1_T2.jpg] color_mode=Default view=Hyperstack");
getDimensions(w, h, c, z, t); print("reopen q_Z1_T2 " + w + "x" + h + " z" + z + " t" + t);
close("*");
print("EXPORTTEST DONE");
