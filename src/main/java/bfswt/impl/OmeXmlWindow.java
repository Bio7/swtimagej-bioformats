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

import java.io.StringReader;
import java.io.StringWriter;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeColumn;
import org.eclipse.swt.widgets.TreeItem;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import bfswt.Ui;
import ij.IJ;
import loci.plugins.in.ImportProcess;

/** The OME-XML metadata as a tree (elements and attributes) and as text. */
final class OmeXmlWindow {

	private OmeXmlWindow() {
	}

	static void show(ImportProcess process) {

		String xml;
		Document doc;
		try {
			xml = process.getOMEXML();
			DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
			f.setNamespaceAware(false);
			doc = f.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
			Transformer t = TransformerFactory.newInstance().newTransformer();
			t.setOutputProperty(OutputKeys.INDENT, "yes");
			t.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
			StringWriter w = new StringWriter();
			t.transform(new DOMSource(doc), new StreamResult(w));
			xml = w.toString();
		} catch(Exception e) {
			IJ.log("Bio-Formats (SWT): no OME-XML (" + e + ")");
			return;
		}
		String title = "OME Metadata - " + process.getIdName(), text = xml;
		Ui.sync(() -> open(title, doc, text));
	}

	private static void open(String title, Document doc, String xml) {

		Shell shell = new Shell(Ui.display(), SWT.SHELL_TRIM);
		shell.setText(title);
		shell.setLayout(new FillLayout());
		CTabFolder tabs = new CTabFolder(shell, SWT.BORDER);
		CTabItem treeTab = new CTabItem(tabs, SWT.NONE);
		treeTab.setText("Tree");
		Tree tree = new Tree(tabs, SWT.BORDER | SWT.FULL_SELECTION);
		tree.setHeaderVisible(true);
		TreeColumn cn = new TreeColumn(tree, SWT.LEFT);
		cn.setText("Element / attribute");
		cn.setWidth(340);
		TreeColumn cv = new TreeColumn(tree, SWT.LEFT);
		cv.setText("Value");
		cv.setWidth(420);
		TreeItem root = new TreeItem(tree, SWT.NONE);
		fill(root, doc.getDocumentElement());
		root.setExpanded(true);
		for(TreeItem child : root.getItems())
			child.setExpanded(true);
		treeTab.setControl(tree);
		CTabItem textTab = new CTabItem(tabs, SWT.NONE);
		textTab.setText("XML");
		Text text = new Text(tabs, SWT.MULTI | SWT.READ_ONLY | SWT.H_SCROLL | SWT.V_SCROLL);
		text.setText(xml);
		textTab.setControl(text);
		tabs.setSelection(treeTab);
		shell.setSize(820, 640);
		shell.open();
	}

	private static void fill(TreeItem item, Element e) {

		item.setText(0, e.getTagName());
		NamedNodeMap a = e.getAttributes();
		StringBuilder summary = new StringBuilder();
		for(int i = 0; i < a.getLength(); i++) {
			Node n = a.item(i);
			if(n.getNodeName().startsWith("xmlns") || n.getNodeName().startsWith("xsi:"))
				continue;
			TreeItem ai = new TreeItem(item, SWT.NONE);
			ai.setText(new String[]{n.getNodeName(), n.getNodeValue()});
			if(n.getNodeName().equals("ID") || n.getNodeName().equals("Name"))
				summary.append(summary.length() > 0 ? ", " : "").append(n.getNodeValue());
		}
		item.setText(1, summary.toString());
		for(Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) {
			if(c instanceof Element)
				fill(new TreeItem(item, SWT.NONE), (Element)c);
			else if(c.getNodeType() == Node.TEXT_NODE && !c.getNodeValue().trim().isEmpty()) {
				TreeItem ti = new TreeItem(item, SWT.NONE);
				ti.setText(new String[]{"(text)", c.getNodeValue().trim()});
			}
		}
	}
}
