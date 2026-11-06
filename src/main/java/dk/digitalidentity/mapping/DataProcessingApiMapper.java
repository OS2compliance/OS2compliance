package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.DataProcessingCategoryEO;
import dk.digitalidentity.model.api.DataProcessingEO;
import dk.digitalidentity.model.api.DataProcessingReceiverEO;
import dk.digitalidentity.model.entity.DataProcessing;
import dk.digitalidentity.model.entity.DataProcessingCategoriesRegistered;
import dk.digitalidentity.model.entity.data_processing.DataProcessingInfoReceiver;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DataProcessingApiMapper {

	@Mappings({
			@Mapping(source = "managementProcedure", target = "userManagementProcedure"),
			@Mapping(source = "registeredCategories", target = "personCategories")
	})
	DataProcessingEO toEO(DataProcessing dataProcessing);

	@Mappings({
			@Mapping(source = "personCategoriesRegisteredIdentifier", target = "categoryIdentifier"),
			@Mapping(source = "personCategoriesInformationIdentifiers", target = "informationIdentifiers"),
			@Mapping(source = "informationReceivers", target = "receivers")
	})
	DataProcessingCategoryEO toEO(DataProcessingCategoriesRegistered category);

	@Mappings({
			@Mapping(source = "choiceValue.identifier", target = "identifier"),
			@Mapping(source = "receiverLocation", target = "location")
	})
	DataProcessingReceiverEO toEO(DataProcessingInfoReceiver receiver);
}
