package fr.sparna.rdf.jena.shacl;

import fr.sparna.rdf.jena.JenaResultSetHandlers;
import fr.sparna.rdf.jena.ModelReadingUtils;
import fr.sparna.rdf.jena.ModelRenderingUtils;
import fr.sparna.rdf.jena.QueryExecutionLocalService;
import fr.sparna.rdf.jena.QueryExecutionService;
import fr.sparna.rdf.vocabularies.SCHEMA;
import fr.sparna.rdf.vocabularies.SHACL_PLAY;
import fr.sparna.rdf.vocabularies.SHUI;
import org.apache.jena.rdf.model.Literal;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.sparql.vocabulary.FOAF;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.apache.jena.vocabulary.SKOS;
import org.topbraid.shacl.vocabulary.SH;

import java.util.*;
import java.util.stream.Collectors;

public class NodeShape extends Shape  {
	
	// cache of property shapes
	protected List<PropertyShape> properties = null;

	/**
	 * @deprecated
	 * @param nodeShape
	 */
	public NodeShape(Resource nodeShape) {  
	    super(nodeShape, new ShapesGraph(nodeShape.getModel()));
	}

	public NodeShape(Resource nodeShape, ShapesGraph shapesGraph) {  
	    super(nodeShape, shapesGraph);
	}

	/***** TARGET SPECIFICATIONS *******/

	/**
	 * @return The values of SH.targetClass, or an empty list if none 
	 */
	public List<Resource> getTargetClass() {
		return ModelReadingUtils.readObjectAsResource(resource, SH.targetClass);
	}

	/**
	 * @return The values of SH.targetSubjectsOf, or an empty list if none 
	 */
	public List<Resource> getTargetSubjectsOf() {
		return ModelReadingUtils.readObjectAsResource(resource, SH.targetSubjectsOf);
	}

	/**
	 * @return The values of SH.targetObjectsOf, or an empty list if none 
	 */
	public List<Resource> getTargetObjectsOf() {
		return ModelReadingUtils.readObjectAsResource(resource, SH.targetObjectsOf);
	}

	/**
	 * @return The values of SH.target, or an empty list if none 
	 */
	public List<Resource> getTarget() {
		return ModelReadingUtils.readObjectAsResource(resource, SH.target);
	}

	/**
	 * @return The values of SH.targetNode, or an empty list if none 
	 */	
	public List<Resource> getTargetNode() {
		return ModelReadingUtils.readObjectAsResource(resource, SH.targetNode);
	}

	/**
	 * @return All targeted classes, that is the sh:targetClass resources value if present, plus the node shape itself if it is a class, or an empty list if none
	 */
	public List<Resource> getAllTargetedClasses() {
		List<Resource> targets = resource.listProperties(SH.targetClass).toList().stream()
				.map(s -> s.getResource())
				.collect(Collectors.toList());
		
		if(this.isClassShape()) {
			targets.add(this.resource);
		}

		return targets;
	}

	/**
	 * @return true if getTargetClasses() contains the given classUri 
	 */
	public boolean isTargeting(Resource classUri) {
		return this.getAllTargetedClasses().stream().filter(tc -> tc.equals(classUri)).findFirst().isPresent();
	}

	/**
	 * @return true if this node shape has at least one target 
	 * (sh:targetClass or itself a class, sh:targetSubjectsOf, sh:targetObjectsOf, sh:targetNode or sh:target)
	 */
	public boolean hasTarget() {
		return 
			getAllTargetedClasses().size() > 0
			||
			getTargetSubjectsOf().size() > 0
			||
			getTargetObjectsOf().size() > 0
			||
			getTarget().size() > 0
			||
			getTargetNode().size() > 0
		;
	}

	public Literal getShTargetShSelect() {
		return Optional.ofNullable(this.resource.getPropertyResourceValue(SH.target)).map(
				r -> Optional.ofNullable(r.getProperty(SH.select)).map(l -> l.getLiteral()).orElse(null)
		).orElse(null);
	}

	/**
	 * @param resource a focus node
	 * @return true if this node shape targets the given resource, using the Model of the resource.
	 * Use only for local models, otherwise use the other targets() method with a QueryExecutionService
	 */
	public boolean targets(Resource resource) {
		return this.targets(resource, new QueryExecutionLocalService(resource.getModel()));
	}

	/**
	 * Tests all the targets of this node shape against the given resource, using the given QueryExecutionService to run queries.
	 * sh:targetClass will translate to an ASK query on rdf:type/rdfs:subClassOf*, sh:targetSubjectsOf and sh:targetObjectsOf will translate to an ASK query on the given property,
	 * sh:targetNode will translate to a simple equality test, and sh:target will translate to an ASK query on the given SPARQL query, with the resource bound to ?this using VALUES 
	 * @param resource a focus node
	 * @param queryExecutionService a QueryExecutionService to run tests queries on the targets	
	 * 		
	 */
	public boolean targets(Resource resource, QueryExecutionService queryExecutionService) {
		if(resource == null) {
			return false;
		}

		// sh:targetClass
		if(this.getAllTargetedClasses().stream().anyMatch(tc -> {
			String askQuery = "PREFIX rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#> ASK { ?this rdf:type/rdfs:subClassOf* <" + tc.getURI() + "> }";
			return queryExecutionService.executeAskQuery(askQuery, QueryExecutionService.buildQuerySolution("this", resource));
		})) {
			return true;
		}
		// sh:targetSubjectsOf
		if(this.getTargetSubjectsOf().stream().anyMatch(p -> {
			String askQuery = "ASK { ?this <" + p.getURI() + "> ?o }";
			return queryExecutionService.executeAskQuery(askQuery, QueryExecutionService.buildQuerySolution("this", resource));
		})) {
			return true;
		}
		//sh:targetObjectsOf
		if(this.getTargetObjectsOf().stream().anyMatch(p -> {
			String askQuery = "ASK { ?x <" + p.getURI() + "> ?this }";
			return queryExecutionService.executeAskQuery(askQuery, QueryExecutionService.buildQuerySolution("this", resource));
		})) {
			return true;
		}
		// sh:targetNode
		if(this.getTargetNode().stream().anyMatch(n -> n.equals(resource))) {
			return true;
		}
		// sh:target+sh:select
		if(this.getShTargetShSelect() != null) {
			String selectQuery = this.getShTargetShSelect().getString();
			// Add VALUES clause to bind ?this to the resource
			selectQuery += " VALUES ?this { <" + resource.getURI() + "> }";
			return queryExecutionService.executeSelectQuery(
				selectQuery,
				JenaResultSetHandlers::convertToListOfMaps
			).stream().findFirst().isPresent();
		}
		return false;
	}


	/***** / TARGET SPECIFICATIONS *******/


	/***** SIMPLE ACCESSORS (in addition to those defined at Shape level)  *******/

	/**
	 * @return The sh:closed Literal value
	 */
	public Optional<Literal> getShClosed() {
		return ModelReadingUtils.getOptionalLiteral(resource,SH.closed);
	}

	public List<SparqlConstraint> getShSparql() {
		return this.resource.listProperties(SH.sparql).toList().stream().map( c-> c.getResource()).map(r -> new SparqlConstraint(r)).collect(Collectors.toList());
	}	

	/**
	 * @return The list of foaf:depiction values, if present, or an empty list if not present
	 */
	public List<Resource> getDepiction() {
		return ModelReadingUtils.readObjectAsResource(resource, FOAF.depiction);
	}

	public List<Resource> getShaclPlayIsRootOf() {
		return ModelReadingUtils.readObjectAsResource(this.resource, this.resource.getModel().createProperty(SHACL_PLAY.IS_ROOT_OF));
	}

	/***** / SIMPLE ACCESSORS  *******/


	/***** SUBCLASS OF MANAGEMENT + SUPER SHAPES MANAGEMENT  *******/

	/**
	 * @return true if this NodeShape is also an rdfs:Class
	 */
	public boolean isClassShape() {
		return resource.hasProperty(RDF.type, RDFS.Class);
	}

	/**
	 * @return The list of rdfs:subClassOf of this node shape excluding owl:Thing, if present, or an empty list if none
	 */
	public List<Resource> getSubClassOf() {
		return resource.listProperties(RDFS.subClassOf).toList().stream()
				.map(s -> s.getResource())
				.filter(r -> { return r.isURIResource() && !r.getURI().equals(OWL.Thing.getURI()); })
				.collect(Collectors.toList());
	}

	public List<Resource> getRdfsSubClassOf() {
		return NodeShape.getRdfsSubClassOfOf(resource);
	}

	/**
	 * @return the list of resources that this resource is a rdfs:subClassOf of, excluding owl:Thing and blank nodes.
	 */
	public static List<Resource> getRdfsSubClassOfOf(Resource resource) {
		return resource.listProperties(RDFS.subClassOf).toList().stream()
				.map(s -> s.getResource())
				.filter(r -> { return r.isURIResource() && !r.getURI().equals(OWL.Thing.getURI()); })
				.collect(Collectors.toList());
	}

	/**
	 * @return true if theClass is a rdfs:subClassOf c, recursively
	 */
	public static boolean isASubClassOf(Resource theClass, Resource c) {

		List<Resource> superclasses = NodeShape.getRdfsSubClassOfOf(theClass);
		if(superclasses.isEmpty()) return false;

		for(Resource aSuperClass: superclasses){
			if(c.getURI().equals(aSuperClass.getURI())) {
				return true;
			} else {
				if(isASubClassOf(aSuperClass, c)) return true;
			}
		}

		return false;
	}

	public List<Resource> getShTargetClassRdfsSubclassOfInverseOfShTargetClass() {
		Set<Resource> result = new HashSet<Resource>();
		List<Resource> targetClasses = this.getAllTargetedClasses();
		if(targetClasses != null) {
			
			List<Resource> subClassesOf = targetClasses.stream().flatMap( t -> NodeShape.getRdfsSubClassOfOf(t).stream()).collect(Collectors.toList());
			
			if(subClassesOf != null && subClassesOf.size() > 0) {
				for (Resource aSuperClass : subClassesOf) {
					List<Resource> shapeWithThisTarget = this.resource.getModel().listStatements(null, SH.targetClass, aSuperClass).toList().stream().map(s -> s.getSubject()).collect(Collectors.toList());
					for (Resource aShapeWithSuperClassAsTarget : shapeWithThisTarget) {
						result.add(aShapeWithSuperClassAsTarget);
					}
				}
			}
		}
		
		return new ArrayList<Resource>(result);
	}

	/**
	 * Returns a list containing :
	 * 1. the shapes that this one is subClassOf 
	 * 2. plus the shapes that target a class, which the class that this shape target is a subClassOf.
	 * 3. plus a shape that is referenced by this shape by a sh:node
	 * 
	 * @return
	 */
	public List<Resource> getSuperShapes() {
		Set<Resource> superShapes = new HashSet<Resource>();
		superShapes.addAll(this.getRdfsSubClassOf());
		superShapes.addAll(this.getShTargetClassRdfsSubclassOfInverseOfShTargetClass());
		superShapes.addAll(this.getShNodeAsList());
		return new ArrayList<Resource>(superShapes);
	}

	/***** / SUBCLASS OF MANAGEMENT  *******/


	/***** PROPERTY SHAPES MANAGEMENT  *******/

	/**
	 * @return the raw values of sh:property, or an empty list if none
	 */
	public List<Resource> getShProperty() {
		return ModelReadingUtils.readObjectAsResource(resource, SH.property);
	}

	/**
	 * @return the property shapes of this node shape, with lazy loading and caching
	 */
	public List<PropertyShape> getProperties() {
		if(this.properties != null) {
			return properties;
		} else {
			this.properties = this.readProperties();
			return this.properties;
		}
	}

	/**
	 * @param shuiRole a property role in the SHUI namespace
	 * @return all property shapes of this node shape that have the given shuiRole or the equivalent dash role, or an empty list if none
	 */
	public List<PropertyShape> getPropertiesWithRole(Resource shuiRole) {	
		List<PropertyShape> result = new ArrayList<>();
		result.addAll(this.getProperties().stream().filter(ps -> ps.getPropertyRoles().stream().anyMatch(r -> r.equals(shuiRole))).collect(Collectors.toList()));
		Resource dashRole = SHUI.getSameDashRole(shuiRole);
		if(dashRole != null) {
			result.addAll(this.getProperties().stream().filter(ps -> ps.getPropertyRoles().stream().anyMatch(r -> r.equals(dashRole))).collect(Collectors.toList()));
		}
		return result;
	}

	/**
	 * @param shuiRole a property role in the SHUI namespace
	 * @return the first property shape with the given role, by recursing up the node shape hierarchy or null if none is found
	 */
	public List<PropertyShape> getInheritedPropertiesWithRole(Resource shuiRole, boolean overridePropertiesWithSamePredicate) {
		List<PropertyShape> result = new ArrayList<>();
		result = this.getPropertiesWithRole(shuiRole);

		// also look in the super shapes
		for(NodeShape superNodeShape : this.getShNodeShapes()) {
			List<PropertyShape> inheritedProperties = superNodeShape.getInheritedPropertiesWithRole(shuiRole, overridePropertiesWithSamePredicate);
			// don't add inherited properties coming from "super shapes" if they have the same predicate
			// as a more specific property
			for(PropertyShape ps : inheritedProperties) {
				if(
					!overridePropertiesWithSamePredicate
					||
					result.stream().filter(aPropShape -> aPropShape.getPropertyPath().equals(ps.getPropertyPath())).findAny().isEmpty()
				) {
					result.add(ps);
				}
			}
		}

		return result;
	}

	public List<PropertyShape> getInheritedProperties() {	
		// by default, overwrite properties from super shapes with the more specific ones
		return this.getInheritedProperties(true);
	}

	public List<PropertyShape> getInheritedProperties(boolean overridePropertiesWithSamePredicate) {	
		List<PropertyShape> finalProperties = new ArrayList<>();
		// make a copy to avoid changind the inner this.properties list
		finalProperties.addAll(this.getProperties());

		// add the properties of the super shapes
		for(NodeShape superNodeShape : this.getShNodeShapes()) {
			List<PropertyShape> inheritedProperties = superNodeShape.getInheritedProperties(overridePropertiesWithSamePredicate);
			// don't add inherited properties coming from "super shapes" if they have the same predicate
			// as a more specific property
			for(PropertyShape ps : inheritedProperties) {
				if(
					!overridePropertiesWithSamePredicate
					||
					finalProperties.stream().filter(aPropShape -> aPropShape.getPropertyPath().equals(ps.getPropertyPath())).findAny().isEmpty()
				) {
					finalProperties.add(ps);
				}
			}
		}

		// sort the whole list
		finalProperties.sort(new PropertyShape.PropertyShapeComparator());		 
		return finalProperties;	
	}

	/**
	 * @return the values of sh:property as PropertyShape, sorted, or an empty list if none
	 */
	private List<PropertyShape> readProperties() {	
		List<PropertyShape> theProperties = this.getShProperty().stream().map(r -> new PropertyShape(r, this.shapesGraph)).collect(Collectors.toList());
		theProperties.sort(new PropertyShape.PropertyShapeComparator());	 
		return theProperties;	
	}



	/***** / PROPERTY SHAPES MANAGEMENT  *******/


	/***** USAGE INDICATOR  *******/

	public boolean isUsedInShapesGraph() {
		List<Shape> usage = getUsage();
		return (usage.size() > 0);
	}

	/**
	 * 
	 * @return the list of NodeShapes and Property shapes that refer to this NodeShape in the shapes graph, 
	 * either through sh:node, sh:qualifiedValueShape or rdfs:subClassOf, or sh:class targeting a class that is the target of this one
	 */
	public List<Shape> getUsage() {

		// iterate through all shapes in the model and find those that refer to this node shape
		// use a shape to avoid returning a property shape 3 times if it is used in multiple node shapes
		Set<Shape> usage = new HashSet<>();
		ShapesGraph graph = (this.shapesGraph != null)?shapesGraph:new ShapesGraph(this.getResource().getModel());
		for(NodeShape ns : graph.getAllNodeShapes()) {

			// check if this node shape is used in sh:node			
			if(ns.getShNodeAsList().stream().filter(n -> n.equals(this.getResource())).findFirst().isPresent()) {
				usage.add(ns);
			}
			// check if this node shape is used in a rdfs:subClassOf
			if(ns.getRdfsSubClassOf().stream().filter(c -> c.equals(this.getResource())).findFirst().isPresent()) {
				usage.add(ns);
			}

			// check all property shapes
			for(PropertyShape ps : ns.getProperties()) {

				// check if this node shape is used in sh:qualifiedValueShape
				if(ps.getShQualifiedValueShape().map(n -> n.equals(this.getResource())).orElse(false)) {
					usage.add(ps);
				}
				// check if this node shape is used in sh:node
				if(ps.getShNode().map(n -> n.equals(this.getResource())).orElse(false)) {
					usage.add(ps);
				}
				// check if this node shape is used in sh:class targeting a class that is the target of this one
				if(ps.getShClass().map(c -> this.getAllTargetedClasses().stream().filter(tc -> tc.equals(c)).findFirst().isPresent()).orElse(false)) {
					usage.add(ps);
				}
				// check if this node shape is used in an sh:or containing a sh:node or a sh:class targeting a class that is the target of this one
				if(ShOrReadingUtils.readShNodeInShOr(ps.getShOr()).stream().filter(n -> n.equals(this.getResource())).findFirst().isPresent()) {
					usage.add(ps);
				}				
				if(ShOrReadingUtils.readShClassInShOr(ps.getShOr()).stream().filter(c -> this.getAllTargetedClasses().stream().filter(tc -> tc.equals(c)).findFirst().isPresent()).findFirst().isPresent()) {
					usage.add(ps);
				}
			}		
		}
		return new ArrayList<>(usage);
	}

	/***** / USAGE INDICATOR  *******/
		
	/***** TEXTUAL ANNOTATIONS (label, description)  *******/

	@Override
	public String getDisplayLabel(Model owlModel, String lang) {
		// try with skos:prefLabel
		String result = ModelRenderingUtils.render(this.getSkosPrefLabel(lang), true);
		
		// try with sh:name (SHACl 1.2)
		if(result == null) {
			result = ModelRenderingUtils.render(this.getShName(lang), true);
		}

		// try with rdfs:label
		if(result == null) {
			result = ModelRenderingUtils.render(this.getRdfsLabel(lang), true);
		}	
		
		// try with schema:name
		if(result == null) {
			result = ModelRenderingUtils.render(this.getSchemaName(lang), true);
		}

		if(owlModel != null){
			if(this.getAllTargetedClasses().size() > 0) {
				if(result == null) {
					// otherwise if we have skos:prefLabel on the class, take it
					for (Resource t : this.getAllTargetedClasses()) {
						String res = ModelRenderingUtils.render(ModelReadingUtils.readLiteralInLang(owlModel.getResource(t.getURI()), SKOS.prefLabel, lang), true);
						if (res != null) {
							result = res;
						}
					}
				}

				if(result == null) {
					// otherwise if we have rdfs:label on the class, take it
					for (Resource t : this.getAllTargetedClasses()) {
						String res = ModelRenderingUtils.render(ModelReadingUtils.readLiteralInLang(owlModel.getResource(t.getURI()), RDFS.label, lang), true);
						if (res != null) {
							result = res;
						}
					}
				}

				if(result == null) {
					// otherwise if we have schema:name on the class, take it
					for (Resource t : this.getAllTargetedClasses()) {
						String res = ModelRenderingUtils.render(ModelReadingUtils.readLiteralInLang(owlModel.getResource(t.getURI()), SCHEMA.name, lang), true);
						if (res != null) {
							result = res;
						}
					}
				}
			}
		}
		
		// default to short form or id
		if(result == null) {
			result = this.getShortFormOrId();
		}
		
		return result;
	}

	@Override
	public String getDisplayLabel(String lang) {
		return this.getDisplayLabel(null, lang);
	}

	@Override
	public String getDisplayDescription(Model owlModel, String lang) {
		// try with skos:definition
		String result = ModelRenderingUtils.render(this.getSkosDefinition(lang), true);
		
		// try wit sh:description (SHACL 1.2)
		if(result == null) {
			result = ModelRenderingUtils.render(this.getShDescription(lang), true);
		}

		// try with rdfs:comment
		if(result == null) {
			result = ModelRenderingUtils.render(this.getRdfsComment(lang), true);
		}

		// try with schema:description
		if(result == null) {
			result = ModelRenderingUtils.render(this.getSchemaDescription(lang), true);
		}

		if(owlModel != null) {
			if(this.getAllTargetedClasses().size() > 0) {
				if(result == null) {
					// otherwise if we have skos:definition on the class, take it
					for (Resource t : this.getAllTargetedClasses()) {
						String res = ModelRenderingUtils.render(ModelReadingUtils.readLiteralInLang(owlModel.getResource(t.getURI()), SKOS.definition, lang), true);
						if (res != null) {
							result = res;
						}
					}
				}

				if(result == null) {
					// otherwise if we have rdfs:comment on the class, take it
					for (Resource t : this.getAllTargetedClasses()) {
						String res = ModelRenderingUtils.render(ModelReadingUtils.readLiteralInLang(owlModel.getResource(t.getURI()), RDFS.comment, lang), true);
						if (res != null) {
							result = res;
						}
					}
				}

				if(result == null) {
					// otherwise if we have schema:description on the class, take it
					for (Resource t : this.getAllTargetedClasses()) {
						String res = ModelRenderingUtils.render(ModelReadingUtils.readLiteralInLang(owlModel.getResource(t.getURI()), SCHEMA.description, lang), true);
						if (res != null) {
							result = res;
						}
					}
				}
			}
		}

		return result;
	}

	@Override
	public String getDisplayDescription(String lang) {
		return this.getDisplayDescription(null, lang);
	}

	@Override
	public String getDisplayColor() {
		return 
			this.getOptionalWithInheritance(true, Shape::getShaclPlayColor)
			.map(spc -> ModelRenderingUtils.render(spc, true))
			.orElse(null);
	}

	@Override
	public String getDisplayBackgroundColor() {
		return 
			this.getOptionalWithInheritance(true, Shape::getShaclPlayBackgroundColor)
			.map(spbc -> ModelRenderingUtils.render(spbc, true))
			.orElse(null);
	}

	/***** / TEXTUAL ANNOTATIONS (label, description)  *******/

	/***** OTHER UTILITY ACCESSOR FUNCTIONS ********/

	public Boolean isClosed() {
		return getShClosed().map(l -> l.getBoolean()).orElse(false);
	}	

	/**
	 * @return true if this node shape has no active property shapes (direct or through inheritance) and no target, meaning it 
	 * describes only the value nodes of some property shapes
	 */
	public boolean isPureValueShape() {
		// Warning : any change to here might break JSON schema algorithm
		return getInheritedProperties().stream().filter(ps -> !ps.isDeactivated()).findFirst().isEmpty() && !this.hasTarget();
	}

	/**
	 * @return true if this node shape has no active property shapes (direct or through inheritance) and has only one sh:rule
	 */
	public boolean isPureRuleShape() {
		// Warning : any change to here might break JSON schema algorithm
		return getInheritedProperties().stream().filter(ps -> !ps.isDeactivated()).findFirst().isEmpty() && this.getShRule().size() > 0;
	}

	public Boolean isRootOfOrHasTarget() {
		return (!getShaclPlayIsRootOf().isEmpty()) || this.hasTarget();
	}	

	/***** / OTHER UTILITY ACCESSOR FUNCTIONS ********/

}