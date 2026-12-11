package fr.sparna.rdf.shacl.diagram.serialize;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import org.apache.commons.io.FileUtils;

import fr.sparna.rdf.shacl.diagram.PlantUmlDiagramOutput;
import net.sourceforge.plantuml.utils.Log;

public class PlantUmlHtmlSerializer {

	public void serialize(List<PlantUmlDiagramOutput> diagrams, OutputStream output) throws IOException {
		for (PlantUmlDiagramOutput oneDiagram : diagrams) {
			output.write("<div>\n".getBytes());	
			if(oneDiagram.getDisplayTitle() != null) {
				output.write(("<h2>"+oneDiagram.getDisplayTitle()+"</h2>\n").getBytes());					
			}
			if(oneDiagram.getDiagramDescription() != null) {
				output.write(("<p>"+oneDiagram.getDiagramDescription()+"</p>\n").getBytes());
			}
			// render in SVG inside HTML
			PlantUmlSvgSerializer svgSerializer = new PlantUmlSvgSerializer();
			svgSerializer.serializeInSVG(oneDiagram.getPlantUmlString(), output);
			output.write("\n".getBytes());
			output.write("<hr /><br />\n".getBytes());
			output.write("</div>\n".getBytes());
		}			
	}

	public void serializeMermaid(List<PlantUmlDiagramOutput> diagrams, OutputStream output) throws IOException {
		for (PlantUmlDiagramOutput oneDiagram : diagrams) {
			
			String title = "";
			if(oneDiagram.getDisplayTitle() != null) {
				title = oneDiagram.getDisplayTitle();
			}
			String description = "";
			if(oneDiagram.getDiagramDescription() != null) {
				description= oneDiagram.getDiagramDescription();
			}
			// render in SVG inside HTML
			File htmlTemplateFile = new File("/home/jaquino/Documents/GitHub/shacl-play/shacl-diagram/src/main/java/source/diagram.html");
			String htmlString = FileUtils.readFileToString(htmlTemplateFile);
			htmlString = htmlString.replace("$title", title);
			htmlString = htmlString.replace("$description", description);
			htmlString = htmlString.replace("$codeMermaid", oneDiagram.getPlantUmlString());
			output.write(htmlString.getBytes());			
		}			
	}

}