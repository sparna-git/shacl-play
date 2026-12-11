package fr.sparna.rdf.shacl.diagram;

	
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.RDFNode;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.vocabulary.RDF;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.topbraid.shacl.vocabulary.SH;

import fr.sparna.rdf.jena.shacl.NodeShape;
import fr.sparna.rdf.jena.shacl.PropertyShape;
import fr.sparna.rdf.shacl.diagram.model.PlantUmlBoxIfc;
import fr.sparna.rdf.shacl.diagram.model.PlantUmlDiagram;
import fr.sparna.rdf.shacl.diagram.model.ResourcePlantUmlBox;
import fr.sparna.rdf.shacl.diagram.model.SimplePlantUmlBox;
import fr.sparna.rdf.shacl.diagram.render.PlantUmlRenderer;

public class PlantUmlDiagramGenerator {

	private Logger log = LoggerFactory.getLogger(this.getClass().getName());

	protected boolean includeSubclassLinks = true;
	protected boolean generateAnchorHyperlink = false;
	protected boolean avoidArrowsToEmptyBoxes = true;
	protected boolean hidePropertiesBoxes = false;
	protected boolean useLabels = true;
	protected String lang;
	protected boolean diagramPlantUML = true;
	
	public PlantUmlDiagramGenerator(
			boolean includeSubclassLinks,
			boolean generateAnchorHyperlink,
			boolean avoidArrowsToEmptyBoxes,
			boolean hidePropertiesBoxes,
			boolean useLabels,
			String lang,
			boolean diagramPlantUML
	) {
		super();
		this.includeSubclassLinks = includeSubclassLinks;
		this.generateAnchorHyperlink = generateAnchorHyperlink;
		this.avoidArrowsToEmptyBoxes = avoidArrowsToEmptyBoxes;
		this.hidePropertiesBoxes = hidePropertiesBoxes;
		this.useLabels = useLabels;
		this.lang = lang;
		this.diagramPlantUML = diagramPlantUML;
	}


	/**
	 * Generate the main diagrams of the documentation for all the NodeShapes in the SHACL graph
	 * @param shaclGraph
	 * @param owlGraph
	 * @return
	 */
	public List<PlantUmlDiagramOutput> generateDiagrams(Model shaclGraph, Model owlGraph) {

		// Get Boxes
		List<Resource> readNodeShapes = this.readNodeShapes(shaclGraph, owlGraph);
		List<PlantUmlBoxIfc> plantUmlBoxes = this.buildBoxes(readNodeShapes);

		// then create the PlanUmlDiagrams
		PlantUmlDiagramReader diagramsReader = new PlantUmlDiagramReader();
		List<PlantUmlDiagram> diagrams = diagramsReader.readDiagrams(plantUmlBoxes, lang);
		
		// Generate Diagram
		List<PlantUmlDiagramOutput> outputDiagram = new ArrayList<>();
		if (!this.diagramPlantUML) {
			outputDiagram = this.outputDiagrams(diagrams, false);
		} else {
			outputDiagram = this.outputDiagramsMermaid(diagrams, false);
		}
		
		return outputDiagram;
	}

	/**
	 * Generate the diagrams for a specific section of the documentation, starting from a specific NodeShape
	 * @param shaclGraph
	 * @param owlGraph
	 * @param nodeShape
	 * @return
	 */
	public List<PlantUmlDiagramOutput> generateDiagramsForSection(
		Model shaclGraph,
		Model owlGraph,
		Resource nodeShape
	) {
		log.trace("Generating diagram for "+nodeShape);

		PlantUmlBoxReader nodeShapeReader = new PlantUmlBoxReader(this.useLabels);	
		
		log.trace("Generate small diagram...");
		// Generate Diagram
		List<PlantUmlBoxIfc> boxesIncludedInTheDiagram = new ArrayList<>();
		// find the main box
		ResourcePlantUmlBox mainBox = nodeShapeReader.read(nodeShape);
		mainBox.setPropertiesBox(nodeShapeReader.readProperties(nodeShape));
		boxesIncludedInTheDiagram.add(mainBox);

		// Add others Resources
		List<NodeShape> relatedShapes = PlantUmlDiagramGenerator.findRelatedShapes(Collections.singletonList(new NodeShape(nodeShape)));	
		relatedShapes.stream().forEach(s -> {
			ResourcePlantUmlBox oldB = nodeShapeReader.read(s.getResource());
			SimplePlantUmlBox newB = PlantUmlDiagramGenerator.toSimplePlantUmlBox(oldB, lang); // create a SimplePlantUmlBox with colors and label
			boxesIncludedInTheDiagram.add(newB);
		});

		// build a Diagram data structure
		PlantUmlDiagram d = new PlantUmlDiagram();
		// we use the NodeShape as the diagram resource
		d.setResource(nodeShape);
		d.setBoxes(boxesIncludedInTheDiagram);
		
		// if is a one Shape and include properties, print diagram
		boolean createDiagram = false;
		if (boxesIncludedInTheDiagram.size() == 1) {
			int nBox = boxesIncludedInTheDiagram
			.stream()
			.filter(b -> b.getPropertiesBox().size() > 0)
			.collect(Collectors.toList())
			.size();
			
			if (nBox > 0) {
				createDiagram = true;
			}		
		} else {
			createDiagram = true;
		}
		
		this.avoidArrowsToEmptyBoxes = false;
		
		log.trace("Rendering diagram in PlantUml...");
		List<PlantUmlDiagramOutput> outputDiagram = new ArrayList<>();
		if (createDiagram) {
			outputDiagram = this.outputDiagrams(Collections.singletonList(d), true);
		}
		return outputDiagram;

	}


	/**
	 * Generate the PlantUml output diagrams from the content of the graph specified as a list of PlantUmlBoxIfc
	 * @param plantUmlBoxes
	 * @return
	 */
	private List<PlantUmlDiagramOutput> outputDiagrams(List<PlantUmlDiagram> diagrams, boolean sectionDiagram) {
		
		// and then render each diagram
		PlantUmlRenderer renderer = new PlantUmlRenderer(this.lang);
		renderer.setGenerateAnchorHyperlink(this.generateAnchorHyperlink);
		// avoid setting this flag if we know there are more than one diagram
		// this garantees that for small diagrams all arrows are always displayed
		renderer.setAvoidArrowsToEmptyBoxes(this.avoidArrowsToEmptyBoxes && diagrams.size() == 1);
		renderer.setIncludeSubclassLinks(this.includeSubclassLinks);
		renderer.setHideProperties(this.hidePropertiesBoxes);
		renderer.setRenderSectionDiagram(sectionDiagram);
		renderer.setUseLabels(this.useLabels);
				
		List<PlantUmlDiagramOutput> codePlantUml = diagrams.stream().map(d -> new PlantUmlDiagramOutput(d, renderer, this.diagramPlantUML)).sorted((o1,o2) -> {
			if(o1.getDiagramOrder() > 0) {
				if(o2.getDiagramOrder() > 0) {
					return ((o1.getDiagramOrder() - o2.getDiagramOrder()) > 0)?1:-1;					
				}else {
					return -1;
				}
			} else {
				if(o2.getDiagramOrder() > 0) {
					return 1;					
				} else {
					// no order, try with title or URI
					return Optional.ofNullable(o1.getDiagramTitle()).orElse(o1.getDiagramUri()).compareTo(Optional.ofNullable(o2.getDiagramTitle()).orElse(o2.getDiagramUri()));
				}
			}
		}).collect(Collectors.toList());
				
		return codePlantUml; //sourceuml.toString();
	}

	private List<PlantUmlDiagramOutput> outputDiagramsMermaid(List<PlantUmlDiagram> diagrams, boolean sectionDiagram) {

		// and then render each diagram
		PlantUmlRenderer renderer = new PlantUmlRenderer(this.lang);
		renderer.setGenerateAnchorHyperlink(this.generateAnchorHyperlink);
		// avoid setting this flag if we know there are more than one diagram
		// this garantees that for small diagrams all arrows are always displayed
		renderer.setAvoidArrowsToEmptyBoxes(this.avoidArrowsToEmptyBoxes && diagrams.size() == 1);
		renderer.setIncludeSubclassLinks(this.includeSubclassLinks);
		renderer.setHideProperties(this.hidePropertiesBoxes);
		renderer.setRenderSectionDiagram(sectionDiagram);
		renderer.setUseLabels(this.useLabels);

		List<PlantUmlDiagramOutput> codeMermaid = diagrams.stream().map(d -> new PlantUmlDiagramOutput(d, renderer, this.diagramPlantUML)).sorted((o1,o2) -> {
			if(o1.getDiagramOrder() > 0) {
				if(o2.getDiagramOrder() > 0) {
					return ((o1.getDiagramOrder() - o2.getDiagramOrder()) > 0)?1:-1;					
				}else {
					return -1;
				}
			} else {
				if(o2.getDiagramOrder() > 0) {
					return 1;					
				} else {
					// no order, try with title or URI
					return Optional.ofNullable(o1.getDiagramTitle()).orElse(o1.getDiagramUri()).compareTo(Optional.ofNullable(o2.getDiagramTitle()).orElse(o2.getDiagramUri()));
				}
			}
		}).collect(Collectors.toList());

		return codeMermaid;
	}
		
	private List<Resource> readNodeShapes(Model shaclGraph, Model owlGraph) {
		
		// read everything typed as NodeShape
		List<Resource> nodeShapes = shaclGraph.listResourcesWithProperty(RDF.type, SH.NodeShape).toList();
				
		// also read everything object of an sh:node or sh:qualifiedValueShape, that maybe does not have an explicit rdf:type sh:NodeShape
		List<RDFNode> nodesAndQualifedValueShapesValues = shaclGraph.listStatements(null, SH.node, (RDFNode)null)
				.andThen(shaclGraph.listStatements(null, SH.qualifiedValueShape, (RDFNode)null))
				.toList().stream()
				.map(s -> s.getObject())
				.collect(Collectors.toList());
		
		// add those to our list
		for (RDFNode n : nodesAndQualifedValueShapesValues) {
			if(n.isResource() && !nodeShapes.contains(n)) {
				nodeShapes.add(n.asResource());
			}
		}
		
		return nodeShapes;
	}
	
	private List<PlantUmlBoxIfc> buildBoxes(List<Resource> nodeShapes) {
				
		// 1. Lire toutes les box
		PlantUmlBoxReader nodeShapeReader = new PlantUmlBoxReader(this.useLabels);		
		List<PlantUmlBoxIfc> plantUmlBoxes = nodeShapes.stream().map(res -> nodeShapeReader.read(res)).sorted((b1,b2) -> {
			if(b1.getNodeShape().isAnon()) {
				if(!b2.getNodeShape().isAnon()) {
					return b1.getNodeShape().toString().compareTo(b2.getNodeShape().toString());
				}else {
					return -1;
				}
			}else {
				if(!b2.getNodeShape().isAnon()) {
					return 1;
				} else {
					return b1.getPlantUmlLabel(this.lang).compareTo(b2.getPlantUmlLabel(this.lang));
				}
			}
		}).collect(Collectors.toList());
		
		// 2. Une fois qu'on a toute la liste, lire les proprietes
		for (PlantUmlBoxIfc aBox : plantUmlBoxes) {
			aBox.setPropertiesBox(nodeShapeReader.readProperties(aBox.getNodeShape()));
		}
		
		return plantUmlBoxes;		
	}

	public static List<NodeShape> findRelatedShapes(List<NodeShape> initialNodeShapes) {
		
		List<NodeShape> relatedShapes = new ArrayList<>();
		
		// iterate on all initial boxes
		for (NodeShape aShape : initialNodeShapes) {
			relatedShapes.addAll(
				aShape.getProperties()
				.stream()
				.map( p -> {
					// return the box corresponding to the value of sh:node or sh:class
					if (p.getShNode().isPresent()) {
						return aShape.getShapesGraph().findNodeShapeByResource(p.getShNode().get().asResource());
					}
					
					if (p.getShClass().isPresent()) {
						// this is returning a list of NodeShapes, but we only want the first one (if any)
						List<NodeShape> foundShapes = aShape.getShapesGraph().findNodeShapeByTargetClass(p.getShClass().get().asResource());
						return foundShapes.isEmpty() ? null : foundShapes.get(0);
					}

					if (p.getShQualifiedValueShape().isPresent()) {
						return aShape.getShapesGraph().findNodeShapeByResource(p.getShQualifiedValueShape().get().asResource());
					}

					return null;
				})
				.filter(r -> r != null)
				.collect(Collectors.toList())
			);

			// read all sh:or...
			for (PropertyShape prop : aShape.getProperties()) {
				if (prop.getShOrShClass() != null) {
					for (Resource aShClass : prop.getShOrShClass()) {
						relatedShapes.addAll(aShape.getShapesGraph().findNodeShapeByTargetClass(aShClass));
					}
				}
				
				if (prop.getShOrShNode() != null) {
					for (Resource aShNode : prop.getShOrShNode()) {
						relatedShapes.add(aShape.getShapesGraph().findNodeShapeByResource(aShNode));
					}
				}
			}
		}

		relatedShapes = relatedShapes
			.stream()
			.filter(b -> b != null)
			.distinct()
			.collect(Collectors.toList());

		return relatedShapes;
	}

	public static SimplePlantUmlBox toSimplePlantUmlBox(ResourcePlantUmlBox b, String lang) {
		String label = b.getPlantUmlLabel(lang);
		// if(b.getNodeShape().isAnon()) {
		// 	label += " "+anonymousCount++;
		// }

		// create box with a label and colors
		SimplePlantUmlBox newBoxSimple = new SimplePlantUmlBox(b.getNodeShape());
		newBoxSimple.setBackgroundColorStringBox(b.getBackgroundColor());
		newBoxSimple.setColorStringBox(b.getColor());
		newBoxSimple.setLabel(label);
		// note : this is necessary so that the renderer can resolve class references to the correct boxes
		newBoxSimple.setTargetClass(b.getTargetClass());

		return newBoxSimple;
	}

}
