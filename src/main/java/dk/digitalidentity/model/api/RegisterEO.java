package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.ID_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.KLE_GROUP_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.KLE_MAIN_GROUP_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.KLE_SUBJECT_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.OFFSET_DATE_TIME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_CRITICALITY_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_DESCRIPTION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_INFORMATION_OBLIGATION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_NAME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_PURPOSE_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.USER_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.VERSION_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Register", description = "A record of processing activity (behandlingsaktivitet)")
public class RegisterEO {
	public enum Criticality {
		CRITICAL, NON_CRITICAL
	}
	public enum InformationObligation {
		YES, NO, UNKNOWN
	}

	@Schema(description = "Internal ID in OS2compliance", accessMode = Schema.AccessMode.READ_ONLY, example = ID_EXAMPLE)
	private Long id;
	@Schema(description = "Resource version, must always match current version when updating", example = VERSION_EXAMPLE)
	private Integer version;
	@Schema(description = "Resource creation date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime createdAt;
	@Schema(description = "Name of creator", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String createdBy;
	@Schema(description = "Resource update date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime updatedAt;
	@Schema(description = "Name of updater", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String updatedBy;
	@Schema(description = "Name of the register", requiredMode = Schema.RequiredMode.REQUIRED, example = REGISTER_NAME_EXAMPLE)
	private String name;
	@Schema(description = "Register description", example = REGISTER_DESCRIPTION_EXAMPLE)
	private String description;
	@Schema(description = "Name of the prebundled package the register was created from, if any", accessMode = Schema.AccessMode.READ_ONLY)
	private String packageName;
	@Schema(description = "Status of the register, from the choice list register-status")
	private ChoiceValueEO status;
	@Schema(description = "Criticality of the register", example = REGISTER_CRITICALITY_EXAMPLE)
	private Criticality criticality;
	@Schema(description = "Responsible users")
	private List<UserEO> responsibleUsers;
	@Schema(description = "Users that are allowed to edit the register without being responsible")
	private List<UserEO> customResponsibleUsers;
	@Schema(description = "Responsible organisation units")
	private List<OrganisationUnitEO> responsibleOus;
	@Schema(description = "Departments")
	private List<OrganisationUnitEO> departments;
	@Schema(description = "What the register regards, from the choice list record-of-processing-activity-regarding")
	private List<ChoiceValueEO> registerRegarding;
	@Schema(description = "Who is responsible for providing information")
	private String informationResponsible;
	@Schema(description = "Emergency plan link")
	private String emergencyPlanLink;
	@Schema(description = "Security precautions")
	private String securityPrecautions;
	@Schema(description = "Purpose of the processing", example = REGISTER_PURPOSE_EXAMPLE)
	private String purpose;
	@Schema(description = "Notes on the purpose")
	private String purposeNotes;
	@Schema(description = "Identifiers of the chosen GDPR legal bases, from the choice lists register-gdpr, register-gdpr-p6 and register-gdpr-p7")
	private Set<String> gdprChoices;
	@Schema(description = "Description of the consent")
	private String consent;
	@Schema(description = "Whether there is an information obligation", example = REGISTER_INFORMATION_OBLIGATION_EXAMPLE)
	private InformationObligation informationObligation;
	@Schema(description = "Description of the information obligation")
	private String informationObligationDesc;
	@Schema(description = "Supplemental legal basis")
	private String supplementalLegalBasis;
	@Schema(description = "Other legal references")
	private String otherLegalReferences;
	@Schema(description = "Accession numbers of the relevant KLE legal references")
	private Set<String> relevantLegalReferences;
	@Schema(description = "Numbers of the KLE main groups", example = KLE_MAIN_GROUP_EXAMPLE)
	private Set<String> kleMainGroups;
	@Schema(description = "Numbers of the KLE groups", example = KLE_GROUP_EXAMPLE)
	private Set<String> kleGroups;
	@Schema(description = "Numbers of the KLE subjects", example = KLE_SUBJECT_EXAMPLE)
	private Set<String> kleSubjects;
	@Schema(description = "Tags")
	private List<TagEO> tags;
	@Schema(description = "Custom properties that can be set on the register, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
