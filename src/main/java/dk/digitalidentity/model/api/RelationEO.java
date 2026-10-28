package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Relation", description = "A relation from one resource to another")
public class RelationEO {
	public enum Type {
		SUPPLIER, CONTACT, TASK, DOCUMENT, TASK_LOG, REGISTER, ASSET, STANDARD_SECTION, THREAT_ASSESSMENT,
		THREAT_ASSESSMENT_RESPONSE, PRECAUTION, DBSASSET, DBSOVERSIGHT, INCIDENT, DPIA
	}

	@Schema(description = "ID of the relation, used to update and delete it")
	private Long relationId;
	@Schema(description = "ID of the resource on the other side of the relation. IDs are unique across all kinds of resources")
	private Long relatedId;
	@Schema(description = "The kind of resource on the other side of the relation")
	private Type relatedType;
	@Schema(description = "The name of the resource on the other side of the relation")
	private String relatedName;
	@Schema(description = "Properties of the relation itself, if it has any")
	private Map<String, String> properties;
}
