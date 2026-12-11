package fr.sparna.rdf.jena.shacl;

import fr.sparna.rdf.jena.ModelReadingUtils;
import fr.sparna.rdf.vocabularies.SCHEMA;
import fr.sparna.rdf.vocabularies.SH12;
import fr.sparna.rdf.vocabularies.SHACL_PLAY;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDFS;
import org.apache.jena.vocabulary.SKOS;
import org.topbraid.shacl.vocabulary.SH;

import java.util.*;
import java.util.stream.Collectors;

public abstract class Shape {
	
	protected Resource resource;
	protected ShapesGraph shapesGraph;

	public Shape(Resource resource, ShapesGraph shapesGraph) {  
	    this.resource = resource;
		this.shapesGraph = shapesGraph;	
	}

	public abstract String getDisplayLabel(Model owlModel, String lang);
	public abstract String getDisplayLabel(String lang);
	public abstract String getDisplayDescription(Model owlModel, String lang);
	public abstract String getDisplayDescription(String lang);
	public abstract String getDisplayColor();
	public abstract String getDisplayBackgroundColor();
	
	/**
	 * @return the underlying Resource
	 */
	public Resource getResource() {
		return resource;
	}

	/******* SIMPLE ACCESSORS FOR SH PROPERTIES *********/

	public Optional<Literal> getShName() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.name);
	}

	/**
	 * @return The sh:name list in the provided language, or an empty list if none is present
	 */
	public List<Literal> getShName(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, SH.name, lang);
	}
	
	public Optional<Literal> getShDescription() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.description);
	}

	/**
	 * @return The sh:description list in the provided language, or an empty list if none is present
	 */
	public List<Literal> getShDescription(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, SH.description, lang);
	}

	public Optional<Resource> getShGroup() {
		return ModelReadingUtils.getOptionalResource(resource, SH.group);
	}

	public Optional<Resource> getShNode() {
		return ModelReadingUtils.getOptionalResource(resource, SH.node);
	}

	public List<Resource> getShNodeAsList() {
		return ModelReadingUtils.readObjectAsResource(resource, SH.node);
	}

	public Optional<Resource> getShClass() {
		return ModelReadingUtils.getOptionalResource(resource, SH.class_);
	}

	public Optional<Resource> getShDatatype() {
		return ModelReadingUtils.getOptionalResource(this.resource, SH.datatype);
	}
	
	public Optional<Resource> getShNodeKind() {
		return ModelReadingUtils.getOptionalResource(this.resource, SH.nodeKind);
	}
	
	public Optional<Literal> getShPattern() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.pattern);
	}

	public Optional<Float> getShOrder() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.order).map(l -> l.getFloat());
	}

	public Optional<Literal> getShOrderAsLiteral() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.order);
	}

	public Optional<Integer> getShMinLength() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.minLength).map(l -> l.getInt());
	}
	
	public Optional<Integer> getShMaxLength() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.maxLength).map(l -> l.getInt());
	}
	
	public Optional<Literal> getShMinInclusive() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.minInclusive);
	}
	
	public Optional<Literal> getShMaxInclusive() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.maxInclusive);
	}
	
	public Optional<Literal> getShMinExclusive() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.minExclusive);
	}
	
	public Optional<Literal> getShMaxExclusive() {
		return ModelReadingUtils.getOptionalLiteral(this.resource, SH.maxExclusive);
	}

	public Optional<Boolean> getShDeactivated() {
		return ModelReadingUtils.getOptionalLiteral(this.resource,SH.deactivated).map(l -> l.getBoolean());
	}

	public RDFList getShOr() {
		if (resource.hasProperty(SH.or)) {
			return resource.getProperty(SH.or).getObject().as(RDFList.class); 
		} else {
			return null;
		}		
	}

	public List<Literal> getShLanguageIn() {
		Optional<Resource> list = ModelReadingUtils.getOptionalResource(this.resource, SH.languageIn);
		if(list.isPresent()) {
			List<RDFNode> languages = ModelReadingUtils.asJavaList(list.get());
			return languages.stream().filter(n -> n.isLiteral()).map(n -> n.asLiteral()).collect(Collectors.toList());
		} else {
			return new ArrayList<Literal>();
		}
	}

	public List<Resource> getShRule() {
		if (resource.hasProperty(SH.rule)) {
			List<Statement> rules = resource.listProperties(SH.rule).toList();
			return rules.stream().map(s -> s.getObject().asResource()).collect(Collectors.toList());
		} else {
			return Collections.emptyList();
		}
	}

	public List<Literal> getAgentInstruction(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, SH12.agentInstruction, lang);
	}


	/****** SIMPLE ACCESSORS FOR NON-SH PROPERTIES *********/

	public List<RDFNode> getSkosExample() {
		return ModelReadingUtils.readObjectAsResourceOrLiteral(resource, SKOS.example);
	}

	public Optional<List<RDFNode>> getSkosExampleAsOptional() {
		if(this.resource.hasProperty(SKOS.example)) {
			return Optional.of(ModelReadingUtils.readObjectAsResourceOrLiteral(resource, SKOS.example));
		} else {
			return Optional.empty();
		}
	}

	/**
	 * @return the optional value of shacl-play:color. See also the entity-level getDisplayColor() method, which should be preferred
	 */
	public Optional<Literal> getShaclPlayColor() {
		return ModelReadingUtils.getOptionalLiteral(resource, resource.getModel().createProperty(SHACL_PLAY.COLOR));
	}

	/**
	 * @return the optional value of shacl-play:backgroundcolor. See also the entity-level getDisplayBackgroundColor() method, which should be preferred
	 */
	public Optional<Literal> getShaclPlayBackgroundColor() {
		return ModelReadingUtils.getOptionalLiteral(resource, resource.getModel().createProperty(SHACL_PLAY.BACKGROUNDCOLOR));
	}

	public Optional<Literal> getShaclPlayShortName() {
		return ModelReadingUtils.getOptionalLiteral(resource, resource.getModel().createProperty(SHACL_PLAY.SHORTNAME));
	}

	/**
	 * @return The rdfs:comment list in the provided language, or an empty list if none is present
	 */
	public List<Literal> getRdfsComment(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, RDFS.comment, lang);
	}
	
	/**
	 * @return The rdfs:label list in the provided language, or an empty list if none is present
	 */
	public List<Literal> getRdfsLabel(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, RDFS.label, lang);
	}

	/**
	 * @return The rdfs:label list in the provided language, or an empty list if none is present
	 */
	public List<Literal> getSchemaName(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, SCHEMA.name, lang);
	}

	/**
	 * @return The rdfs:label list in the provided language, or an empty list if none is present
	 */
	public List<Literal> getSchemaDescription(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, SCHEMA.description, lang);
	}

	/**
	 * @return The skos:prefLabel list in the provided language, or an empty list if none is present
	 */
	public List<Literal> getSkosPrefLabel(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, SKOS.prefLabel, lang);
	}
	
	/**
	 * @return The skos:definition list in the provided language, or an empty list if none is present
	 */
	public List<Literal> getSkosDefinition(String lang) {
		return ModelReadingUtils.readLiteralInLang(resource, SKOS.definition, lang);
	}

	/************** ADVANCED ACCESSOR - NOT LOW LEVEL **********************/

	public String getShortFormOrId() {
		if(this.resource != null && this.resource.isURIResource()) {
			return this.getResource().getModel().shortForm(this.getResource().getURI());
		} else {
			// returns the blank node ID in that case
			return this.resource.asResource().getId().getLabelString();
		}
	}

	/**
	 * @return the URI of the shape if it is a URI resource, or the blank node ID if it is a blank node
	 */
	public String getURIOrId() {
		if(this.resource.isURIResource()) {
			return this.resource.getURI();
		} else {
			// returns the blank node ID in that case
			return this.resource.getId().toString();
		}
	}

	/**
	 * Returns true if the shape could be a literal.
  	 * This is the case if it has a datatype, or if it has a nodeKind of Literal,
  	 * or if it has a languageIn, or if it has minLength, maxLength, minInclusive,
  	 * maxInclusive, minExclusive, or maxExclusive.
	 * @return
	 */
	public boolean couldBeLiteral() {
		  return 
		  resource.hasProperty(SH.datatype)
		  ||
		  ( 
			resource.hasProperty(SH.nodeKind)
			&& 
	  		resource.getProperty(SH.nodeKind).getObject().asResource().equals(SH.Literal) 
		  )
		  ||
		  resource.hasProperty(SH.languageIn)
	  	  ||
		  resource.hasProperty(SH.minLength)
		  ||
		  resource.hasProperty(SH.maxLength)
	  	  ||
		  resource.hasProperty(SH.minInclusive)
		  ||
		  resource.hasProperty(SH.maxInclusive)
	  	  ||
		  resource.hasProperty(SH.minExclusive)
		  ||
		  resource.hasProperty(SH.maxExclusive);
	}

	public boolean isDeactivated() {
		return this.getShDeactivated().orElse(false);
	}

	/************** SH:OR MANAGEMENT **********************/

	public boolean hasShOrShClassOrShNode() {
		return 
				(this.getShOrShClass() != null && this.getShOrShClass().size() > 0)
				|| 
				(this.getShOrShNode() != null && this.getShOrShNode().size() > 0)
		;
	}

	public List<Resource> getShOrShDatatype() {
		if (this.resource.hasProperty(SH.or)) {			
			List<Resource> values = ShOrReadingUtils.readShDatatypeInShOr(this.resource.getProperty(SH.or).getList());
			if(values.size() > 0) {
				return values;
			}
		}		
		return null;
	}
	
	public List<Resource> getShOrShNodeKind() {
		if (this.resource.hasProperty(SH.or)) {			
			List<Resource> values = ShOrReadingUtils.readShNodeKindInShOr(this.resource.getProperty(SH.or).getList());
			if(values.size() > 0) {
				return values;
			}
		}		
		return null;
	}
	
	public List<Resource> getShOrShClass() {
		if (this.resource.hasProperty(SH.or)) {			
			List<Resource> values = ShOrReadingUtils.readShClassInShOr(this.resource.getProperty(SH.or).getList());
			if(values.size() > 0) {
				return values;
			}
		}
		
		return null;
	}
	
	public List<Resource> getShOrShNode() {
		if (this.resource.hasProperty(SH.or)) {			
			List<Resource> values = ShOrReadingUtils.readShNodeInShOr(this.resource.getProperty(SH.or).getList());
			if(values.size() > 0) {
				return values;
			}
		}
		
		return null;
	}

	/************** INHERITANCE ACCESSORS **********************/

	public List<NodeShape> getShNodeShapes() {
		Set<Resource> constrainingShapes = new HashSet<Resource>();
		constrainingShapes.addAll(this.getShNodeAsList());
		return new ArrayList<NodeShape>(constrainingShapes.stream().map(r -> new NodeShape(r, this.shapesGraph)).collect(Collectors.toList()));
	}

	public Optional<NodeShape> getShClassShape() {
		List<NodeShape> shapes = this.getShClass().map(r -> {
			return this.shapesGraph.findNodeShapeByTargetClass(r);
		}).orElse(new ArrayList<NodeShape>());

		return shapes.isEmpty() ? Optional.empty() : Optional.of(shapes.get(0));
	}

	/**
	 * Look up the sh:pattern of this node shape, or if not present, the sh:pattern of its shapes referred to by sh:node, recursively.
	 * @param includeShNodeInheritance
	 * @return
	 */
	public Optional<Literal> getShPattern(boolean includeShNodeInheritance) {
		return getOptionalWithInheritance(includeShNodeInheritance, Shape::getShPattern);
	}

	public Optional<Resource> getShDatatype(boolean includeShNodeInheritance) {
		return getOptionalWithInheritance(includeShNodeInheritance, Shape::getShDatatype);
	}

	public List<Literal> getShLanguageIn(boolean includeShNodeInheritance) {
		return getListWithInheritance(includeShNodeInheritance, Shape::getShLanguageIn);
	}

	public Optional<Resource> getShNodeKind(boolean includeShNodeInheritance) {
		return getOptionalWithInheritance(includeShNodeInheritance, Shape::getShNodeKind);
	}

	public Optional<Resource> getShClass(boolean includeShNodeInheritance) {
		return getOptionalWithInheritance(includeShNodeInheritance, Shape::getShClass);
	}

	public Optional<List<RDFNode>> getSkosExample(boolean includeShNodeInheritance) {
		return getOptionalWithInheritance(includeShNodeInheritance, Shape::getSkosExampleAsOptional);
	}

	/**
	 * Generic method to get a property value with optional SHACL node inheritance.
	 * Recursively checks parent shapes (via sh:node) if the property is not found directly.
	 *
	 * @param includeShNodeInheritance whether to search in parent shapes
	 * @param directAccessor function that extracts the property directly from a shape (without inheritance)
	 * @return the property value if found, either directly or in a parent shape
	 */
	protected <T> Optional<T> getOptionalWithInheritance(
		boolean includeShNodeInheritance,
		java.util.function.Function<Shape, Optional<T>> directAccessor
	) {

		if(!includeShNodeInheritance) {
			return directAccessor.apply(this);
		} else {
			Optional<T> value = directAccessor.apply(this);
			if(value.isPresent()) {
				return value;
			} else {
				for(NodeShape parentShape : this.getShNodeShapes()) {
					Optional<T> parentValue = parentShape.getOptionalWithInheritance(true, directAccessor);
					if(parentValue.isPresent()) {
						return parentValue;
					}
				}
				
				NodeShape parentShape = this.getShClassShape().orElse(null);
				if(parentShape != null) {
					Optional<T> parentValue = parentShape.getOptionalWithInheritance(true, directAccessor);
					if(parentValue.isPresent()) {
						return parentValue;
					}
				}

				return Optional.empty();
			}
		}
	}

	protected <T> List<T> getListWithInheritance(
		boolean includeShNodeInheritance,
		java.util.function.Function<Shape, List<T>> directAccessor
	) {

		if(!includeShNodeInheritance) {
			return directAccessor.apply(this);
		} else {
			List<T> value = directAccessor.apply(this);
			if(!value.isEmpty()) {
				return value;
			} else {
				for(NodeShape parentShape : this.getShNodeShapes()) {
					List<T> parentValue = parentShape.getListWithInheritance(true, directAccessor);
					if(!parentValue.isEmpty()) {
						return parentValue;
					}
				}
				return Collections.emptyList();
			}
		}
	}

	/************** HASHCODE and EQUALS **********************/


	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((resource == null) ? 0 : resource.hashCode());
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		Shape other = (Shape) obj;
		if (resource == null) {
			if (other.resource != null)
				return false;
		} else if (!resource.equals(other.resource))
			return false;
		return true;
	}

	/************** INNER UTILITY CLASSES **********************/

	public static class ShOrderComparator implements Comparator<Resource> {		

		public ShOrderComparator() {
		}

		public static Double getShOrderOf(Resource r) {
			return Optional.ofNullable(r.getProperty(SH.order)).map(s -> s.getDouble()).orElse(null);
		}


		@Override
		public int compare(Resource r1, Resource r2) {
			if (getShOrderOf(r1) != null) {
				if (getShOrderOf(r2) != null) {
					return ((getShOrderOf(r1) - getShOrderOf(r2)) > 0)?1:-1;
				} else {
					return -1;
				}
			} else {
				if (getShOrderOf(r2) != null) {
					return 1;
				} else {
					return 1;
				}
			}
		}
		
	}

	public static class ShapeDisplayLabelComparator implements Comparator<Shape> {

		private Model owlGraph;
		private String lang;		

		public ShapeDisplayLabelComparator(Model owlGraph, String lang) {
			this.owlGraph = owlGraph;
			this.lang = lang;
		}

		@Override
		public int compare(Shape ns1, Shape ns2) {
			if (ns1.getShOrder().orElse(null) != null) {
				if (ns2.getShOrder().orElse(null) != null) {
					return ((ns1.getShOrder().get() - ns2.getShOrder().get()) > 0)?1:-1;
				} else {
					return -1;
				}
			} else {
				if (ns2.getShOrder().orElse(null) != null) {
					return 1;
				} else {
					// both sh:order are null, try with their display label
					return ns1.getDisplayLabel(owlGraph, lang).compareToIgnoreCase(ns2.getDisplayLabel(owlGraph, lang));
				}
			}
		}
		
	}

	public ShapesGraph getShapesGraph() {
		return this.shapesGraph;
	}

}