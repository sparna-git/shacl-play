package fr.sparna.rdf.shacl.diagram.render;

import java.util.stream.Collectors;

import org.apache.jena.rdf.model.Resource;
import org.apache.jena.shacl.vocabulary.SHACLM;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import fr.sparna.rdf.jena.ModelRenderingUtils;
import fr.sparna.rdf.jena.shacl.NodeShape;
import fr.sparna.rdf.shacl.diagram.model.PlantUmlBoxIfc;
import fr.sparna.rdf.shacl.diagram.model.PlantUmlDiagram;
import fr.sparna.rdf.shacl.diagram.model.PlantUmlProperty;

public class PropertyRendererMermaid {

    private Logger log = LoggerFactory.getLogger(this.getClass().getName());

    protected boolean displayPatterns = false;
    protected BoxRendererMermaid boxRenderer;
	protected boolean useLabels = true;

	// the current diagram being rendered	
	protected transient PlantUmlDiagram diagram;

    public PropertyRendererMermaid(
        boolean displayPatterns,
		boolean useLabels,
        BoxRendererMermaid boxRenderer,
        PlantUmlDiagram diagram
    ) {
        this.displayPatterns = displayPatterns;
		this.useLabels = useLabels;
        this.boxRenderer = boxRenderer;
        this.diagram = diagram;
    }

    public String renderProperty(
        PlantUmlProperty property,
        PlantUmlBoxIfc box,
        boolean renderAsDatatypeProperty
	) {
		
		// get the color for the arrow drawn
		String color = "";
		if(property.getDisplayColor() != null) {
			color = "[bold,#"+property.getDisplayColor()+"]";
		}
				
		if (property.getShNode().isPresent()) {
			return renderAsNodeReference(property, box, renderAsDatatypeProperty, color);
		} else if (property.getShClass().isPresent()) {
			return renderAsClassReference(property, box, renderAsDatatypeProperty); 
		} else if (property.getQualifiedValueShape().isPresent() && ( property.getQualifiedValueShape().get().getShNode().isPresent() || property.getQualifiedValueShape().get().getShClass().isPresent() ) ) {
			return renderAsQualifiedShapeReference(property, box, color); 
		} else if (property.getQualifiedValueShape().isPresent() && property.getQualifiedValueShape().get().getShDatatype().isPresent()) {
			return renderAsQualifiedShapeDatatypeProperty(property, box, color); 
		} else if (property.hasShOrShClassOrShNode()) {
			return renderAsOr(property, box,color);
		} else {
			return renderDefault(property, box);
		}
	}

	private String renderAsNodeReference(PlantUmlProperty property, PlantUmlBoxIfc box, Boolean renderAsDatatypeProperty, String colorArrow) {
		String nodeReference = this.diagram.resolveShNodeReference(property.getShNode().get(), this.boxRenderer.getLang());	
		String cardinality = (property.getPlantUmlCardinalityString() == null)? " [0..*]" : property.getPlantUmlCardinalityString();

		if (renderAsDatatypeProperty) {	
			String output = null;
			String keyClass = this.renameClassName(this.boxRenderer.renderQuotedBoxLabel(box));
			String keyValue = this.labelReference(this.renderPropertyLabel(property));			
			output = keyClass + " : +" + keyValue + " #58; " + nodeReference;	

			if (property.getPlantUmlCardinalityString() != null) {
				output += " " + property.getPlantUmlCardinalityString() + " ";
			}
			if (property.getShPattern().isPresent() && this.displayPatterns) {
				output += "(" + ModelRenderingUtils.render(property.getShPattern().get()) + ")" + " ";
			}
			if (property.getShNodeKind().isPresent() && !property.getShNodeKind().get().equals(SHACLM.IRI)) {
				output += ModelRenderingUtils.render(property.getShNodeKind().get()) + " " ;
			}
			output += "\n";
			return output;			
		} else {
			String option = "";
			if (cardinality != null) {
				option += cardinality + " ";
			}
			if (property.getShPattern().isPresent() && this.displayPatterns) {
				option += "(" + ModelRenderingUtils.render(property.getShPattern().get()) + ")" + " ";
			}
			
			// function to merge all arrows that point to the same class
			if (!property.getShGroup().isPresent()) {
				this.boxRenderer.notifyArrow(
					// key : same box, same color, same target
					this.boxRenderer.renderQuotedBoxLabel(box), colorArrow, nodeReference,
					// Values
					this.renderPropertyLabel(property) + option
				);
			}
			
			return null;
		}
	}

	private String renderAsOr(PlantUmlProperty property, PlantUmlBoxIfc box, String colorArrow) {

		// use property local name to garantee unicity of diamond
		String nodeShapeLocalName = box.getNodeShape().getLocalName();
		String nodeshapeId = nodeShapeLocalName.contains(":")?nodeShapeLocalName.split(":")[1]:nodeShapeLocalName;
		String localName = property.getResource().getLocalName();
		if (localName == null) {
		    localName = property.getResource().getId().getLabelString();
		}
		
		// diamond declaration
		String output = "";

		output = "class" + " " + this.renameClassName(this.renderPropertyLabel(property)) + "[\"OR\"]" + "\n"; 
		String orReference = this.renameClassName(this.renderPropertyLabel(property));
		String orValue = this.labelReference(this.renderPropertyLabel(property));

		// added information on link
		String cardinality = (property.getPlantUmlCardinalityString() == null) ? "" : " " + property.getPlantUmlCardinalityString() + " ";
		String shPattern = (property.getShPattern().isPresent() && this.displayPatterns) ? "(" + ModelRenderingUtils.render(property.getShPattern().get()) + ")" + " " : "";

		output += this.renameClassName(this.boxRenderer.renderQuotedBoxLabel(box)) + " --> " + orReference  + " : " + orValue + " " + cardinality + " " + shPattern +"\n";
		
		// now link diamond to each value in the sh:or
		if(property.getShOrShClass() != null) {
			for (Resource shOrShClass : property.getShOrShClass() ) {
				String reference = this.renameClassName(this.diagram.resolveShClassReference(shOrShClass, this.boxRenderer.getLang()));
				output += orReference + " .. " + reference + "\n"  ;
			}			
		}
		if(property.getShOrShNode() != null) {
			for (Resource shOrShNode : property.getShOrShNode() ) {
				String reference = this.renameClassName(this.diagram.resolveShNodeReference(shOrShNode, this.boxRenderer.getLang()));
				output += orReference + " .. " + reference + "\n";
			}
			
		}
		
		return output;
	}

	private String renderAsQualifiedShapeReference(PlantUmlProperty property, PlantUmlBoxIfc box, String colorArrow) {
		String qualifiedValueShapeReference = this.diagram.resolveShNodeReference(property.getShQualifiedValueShape().get(), this.boxRenderer.getLang());	
		
		String option = (property.getPlantUmlQualifiedCardinalityString() != null)?" " + property.getPlantUmlQualifiedCardinalityString() + " ":"";

		if (!property.getShGroup().isPresent()) {
			this.boxRenderer.notifyArrow(
					//codeKey
					this.boxRenderer.renderQuotedBoxLabel(box), colorArrow, qualifiedValueShapeReference,
					//data value
					this.renderPropertyLabel(property) + option
			);
		}
		return null;
	}

	private String renderAsQualifiedShapeDatatypeProperty(PlantUmlProperty property, PlantUmlBoxIfc box, String colorArrow) {

		NodeShape qualifiedValueShape = property.getQualifiedValueShape().get();		
		String output = this.boxRenderer.renderQuotedBoxLabel(box) + " : " + this.renderPropertyLabel(property) + " ";
		
		if (qualifiedValueShape.getShDatatype().isPresent()) {
			output += " #58; " + ModelRenderingUtils.render(qualifiedValueShape.getShDatatype().get()) + " ";
		}		
		
		
		if (property.getPlantUmlQualifiedCardinalityString() != null) {
			output += " " + property.getPlantUmlCardinalityString() + " ";
		}
		if (qualifiedValueShape.getShPattern().isPresent() && this.displayPatterns) {
			output += "{field}" + " " + "(" + ModelRenderingUtils.render(property.getShPattern().get()) + ")" + " ";
		}
		
		return output+" \n";
	}

	private String renderAsClassReference(PlantUmlProperty property, PlantUmlBoxIfc box, boolean renderAsDatatypeProperty) {
		String classReference = diagram.resolveShClassReference(property.getShClass().get(), this.boxRenderer.getLang());
		if(classReference == null) {
			log.warn("Resolved to a null sh:class reference ("+property.getShClass().get()+") on property "+this.renderPropertyLabel(property));
		}
		
		if (renderAsDatatypeProperty) {
			String output = "";

			String keyClass = this.renameClassName(this.boxRenderer.renderQuotedBoxLabel(box));
			String keyValue = this.labelReference(this.renderPropertyLabel(property));
			output = keyClass + " : +" + keyValue + " #58; " + property.getShClass().get().getModel().shortForm(property.getShClass().get().getURI()).replace(":", "#58;") + " ";	
			
			if (property.getPlantUmlCardinalityString() != null) {
				output += " " + property.getPlantUmlCardinalityString() ;
			}
			if (property.getShPattern().isPresent() && this.displayPatterns) {
				output += " " + "(" + ModelRenderingUtils.render(property.getShPattern().get()) + ")" + " ";
			}
			if (property.getShNodeKind().isPresent() && !property.getShNodeKind().get().equals(SHACLM.IRI)) {
				output += " " + ModelRenderingUtils.render(property.getShNodeKind().get()) + " " ;
			}

			output += " \n";		
			return output;			
		} else {
			// TODO : why is this computed here diferently than in renderAsNode ???
			String labelColor = "";
			String labelColorClose = "";
			String cardinality = (property.getPlantUmlCardinalityString() == null)? "[0..*]" : property.getPlantUmlCardinalityString();

			if(property.getDisplayColor() != null) {
				labelColor = "<color:"+property.getDisplayColor()+">"+" ";
				labelColorClose = "</color>";
			}
	
			String option = "";
			if (cardinality != null) {
				option += " " + cardinality + " ";
			}
			if (property.getShPattern().isPresent() && this.displayPatterns) {
				option += "(" + ModelRenderingUtils.render(property.getShPattern().get()) + ")" + " ";
			}

			if (!property.getShGroup().isPresent()) {
				this.boxRenderer.notifyArrow(
					// Key
					this.boxRenderer.renderQuotedBoxLabel(box), labelColor, classReference,
					// data Value
					this.renderPropertyLabel(property) + option
				);
			}
			
			return null;
		}
	}

	private String renderDefault(PlantUmlProperty property, PlantUmlBoxIfc box) {
		
		String keyClass = this.renameClassName(this.boxRenderer.renderQuotedBoxLabel(box));
		String keyValue = this.labelReference(this.renderPropertyLabel(property));
		String output = keyClass + " : " + keyValue + " ";
		
		// if  sh:or value is of kind of datatype , for each property concat with or word .. eg. xsd:string or rdf:langString
		String shOr_Datatype = "";
		if(property.getShOrShDatatype() != null) {
			shOr_Datatype += property.getShOrShDatatype().stream().map(r -> ModelRenderingUtils.render(r)).collect(Collectors.joining(" or ")).replace(":", "#58;");
		}
		if(property.getShOrShNodeKind() != null) {
			shOr_Datatype += property.getShOrShNodeKind().stream().map(r -> ModelRenderingUtils.render(r)).collect(Collectors.joining(" or ")).replace(":", "#58;");
		}
		
		if (property.getShDatatype().isPresent()) {
			output += " #58; " + ModelRenderingUtils.render(property.getShDatatype().get()).replace(":", "#58;") + " ";
		} else if (property.getShDatatype().isEmpty() && !shOr_Datatype.equals("")) {
			output += " #58; " +shOr_Datatype+ " ";
		}
		
		if (property.getPlantUmlCardinalityString() != null) {
			output += " " + property.getPlantUmlCardinalityString() + " ";
		}
		if (property.getShPattern().isPresent() && this.displayPatterns) {
			output += "{field}" + " " + "(" + ModelRenderingUtils.render(property.getShPattern().get()) + ")" + " ";
		}
		if (property.isUniqueLang()) {
			output += "uniqueLang" + " ";
		}
		if (property.getShHasValue().isPresent()) {
			String hasValue = this.labelReference(ModelRenderingUtils.render(property.getShHasValue().get()));
			output += " = " + hasValue + " ";
		}
		
		if (
			 (!property.getShHasValue().isPresent())
			 &&
			 (!property.getShClass().isPresent())
			 &&
			 (!property.getShDatatype().isPresent())
			 &&
			 (!property.getShNode().isPresent())
			 &&					
			 (property.getPlantUmlCardinalityString() == null)
			 &&
			 (property.getShNodeKind().isPresent()) 
			) {
			String nameNodeKind = ModelRenderingUtils.render(property.getShNodeKind().get()); 
			output += " #58;  "+nameNodeKind.split(":")[1];
		}
				
		output += " \n";
		
		return output;
	}

	private String renderPropertyLabel(PlantUmlProperty property) {
		String label = null;
		// first try with labels if we want to
		if(this.useLabels) {
			label = property.getPlantUmlLabel(this.boxRenderer.getLang());
		}
		return label != null && !label.trim().isEmpty() ? label : property.getPathAsSparql();
	}	

	private String renameClassName(String key) {

		String label = "";
		if (key.contains(":")) {
			String getName = key.split(":")[1].replace("\"","");
			label = getName.contains("#") ? "`" + getName + "`" : getName;
		} else if (key.contains(" ")) {
			String replaceQuotes = key.replace("\"","").replace("(","").replace(")","").replace("/", "");
			label = replaceQuotes.replace(" ","")+"_";
		}

		String boxClass = label.length() > 0 ? label : key.replace("\"","") + "\n";
		return boxClass;
	}

	private String labelReference(String reference) {
		String label = reference.contains("#") ? "`" + reference + "`" : reference;
		String labelContainer = label.contains(":") ? label.replace(":", "#58;") : reference;
		return labelContainer;
	}
}
