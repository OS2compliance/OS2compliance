package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.KLE_GROUP_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.KLE_MAIN_GROUP_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.KLE_SUBJECT_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_CRITICALITY_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_DESCRIPTION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_INFORMATION_OBLIGATION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_NAME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.REGISTER_PURPOSE_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "RegisterCreate")
public class RegisterCreateEO {
	@NotEmpty
	@Schema(description = "Name of the register", requiredMode = Schema.RequiredMode.REQUIRED, example = REGISTER_NAME_EXAMPLE)
	private String name;
	@Schema(description = "Register description", example = REGISTER_DESCRIPTION_EXAMPLE)
	private String description;
	@Valid
	@Schema(description = "Status of the register, from the choice list register-status. Defaults to not started when creating, and is kept when omitted on update")
	private ChoiceValueEO status;
	@Schema(description = "Criticality of the register", example = REGISTER_CRITICALITY_EXAMPLE)
	private RegisterEO.Criticality criticality;
	@Valid
	@Schema(description = "Responsible users")
	private List<UserWriteEO> responsibleUsers;
	@Valid
	@Schema(description = "Users that are allowed to edit the register without being responsible")
	private List<UserWriteEO> customResponsibleUsers;
	@Schema(description = "Responsible organisation units, identified by uuid")
	private List<OrganisationUnitEO> responsibleOus;
	@Schema(description = "Departments, identified by uuid")
	private List<OrganisationUnitEO> departments;
	@Valid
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
	private RegisterEO.InformationObligation informationObligation;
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
	@Valid
	@Schema(description = "Tags, identified by id")
	private List<TagEO> tags;
	@Schema(description = "Custom properties that can be set on the register, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
