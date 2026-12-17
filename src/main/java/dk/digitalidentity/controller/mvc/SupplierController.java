package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.dao.AssetOversightDao;
import dk.digitalidentity.dao.ContactDao;
import dk.digitalidentity.model.dto.AssetWithMappingsDTO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetOversight;
import dk.digitalidentity.model.entity.Contact;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.SupplierStatus;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireDeleteAllOrUser;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAllOrUser;
import dk.digitalidentity.security.annotations.sections.RequireSupplier;
import dk.digitalidentity.service.AssetSupplierMappingService;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.SupplierService;
import dk.digitalidentity.service.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Controller
@RequestMapping("suppliers")
@RequireSupplier
@RequiredArgsConstructor
public class SupplierController {
	private final SupplierService supplierService;
	private final ContactDao contactDao;
    private final AssetOversightDao assetOversightDao;

    private final RelationService relationService;
    private final TaskService taskService;
	private final AssetSupplierMappingService assetSupplierMappingService;

	@RequireReadOwnerOnly
	@GetMapping
	public String suppliersList(Model model) {
        model.addAttribute("superuser", SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY));
        return "suppliers/index";
	}

	public record SupplierAssetListDTO(Long assetId,
									   String assetName,
									   Long supplierId,
									   String service,
									   String thirdCountryTransfer,
									   String acceptanceBasis,
									   boolean removable
									   ) {}
	@RequireReadOwnerOnly
	@GetMapping("{id}")
	public String supplier(final Model model, @PathVariable final String id) {
		final Supplier supplier = supplierService.get(Long.valueOf(id))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		final List<Contact> contacts = relationService.findRelatedToWithType(supplier, RelationType.CONTACT).stream()
				.map(r -> r.getRelationAType() == RelationType.CONTACT ? r.getRelationAId() : r.getRelationBId())
				.map(rid -> contactDao.findById(rid).orElse(null))
				.filter(Objects::nonNull)
				.collect(Collectors.toList());

		List<AssetWithMappingsDTO> assetsWithMappings = assetSupplierMappingService.getSupplierWithAssetMappings(supplier.getId());

		Map<RelationType, List<Relatable>> relatedByType = relationService.findAllRelatedTo(supplier)
				.stream()
				.filter(r -> Set.of(RelationType.ASSET, RelationType.DOCUMENT, RelationType.TASK, RelationType.INCIDENT)
						.contains(r.getRelationType()))
				.collect(Collectors.groupingBy(Relatable::getRelationType));

		final List<Relatable> assetRelated = relatedByType.getOrDefault(RelationType.ASSET, Collections.emptyList());
		final List<Relatable> documents = relatedByType.getOrDefault(RelationType.DOCUMENT, Collections.emptyList());
		final List<Relatable> tasks = relatedByType.getOrDefault(RelationType.TASK, Collections.emptyList());
		final List<Relatable> incidents = relatedByType.getOrDefault(RelationType.INCIDENT, Collections.emptyList());

		final List<AssetOversight> assetOversights = assetOversightDao.findAll().stream()
            .filter(o -> o.getAsset().getSupplier() != null && o.getAsset().getSupplier().equals(supplier))
            .toList();

		final List<Long> primaryFor = supplierService.findPrimary(supplier);

		final List<Relatable> allRelatedTo = relationService.findAllRelatedTo(supplier);
		final List<ThreatAssessment> threatAssessments = allRelatedTo.stream()
				.filter(r -> r.getRelationType() == RelationType.THREAT_ASSESSMENT)
				.map(ThreatAssessment.class::cast)
				.collect(Collectors.toList());
		threatAssessments.sort(Comparator.comparing(Relatable::getCreatedAt).reversed());

		model.addAttribute("assetRelationListDTOs", mapToSupplierAssetListDTO(supplier, assetsWithMappings, assetRelated));

        model.addAttribute("oversights", assetOversights);
		model.addAttribute("primaryFor", primaryFor);
        model.addAttribute("changeableSupplier", SecurityUtil.canUpdateAllOrUser());
		model.addAttribute("supplier", supplier);
        model.addAttribute("tasks", tasks);
        model.addAttribute("documents", documents);
        model.addAttribute("assetsRelated", assetRelated);
		model.addAttribute("assetsWithMappings", assetsWithMappings);
		model.addAttribute("threatAssessments", threatAssessments);

        model.addAttribute("incidents", incidents);
		model.addAttribute("contacts", contacts);
		return "suppliers/view";
	}

	private List<SupplierAssetListDTO> mapToSupplierAssetListDTO(Supplier supplier, List<AssetWithMappingsDTO> assetsWithMappings, List<Relatable> assetRelated) {
		Stream<SupplierAssetListDTO> assetWithMappingsStream = assetsWithMappings.stream().map(am -> new SupplierAssetListDTO(
				am.getAssetId(),
				am.getAssetName(),
				am.getSupplierId(),
				am.getService(),
				am.getThirdCountryTransfer() != null ? am.getThirdCountryTransfer().getMessage() : "Nej",
				am.getAcceptanceBasis(),
				false)
		);

		Stream<SupplierAssetListDTO> assetRelatedStream = assetRelated.stream().map(ar -> {

			if (ar instanceof Asset a) {
				final String thirdCountry = a.getSuppliers().stream()
						.filter(s -> supplier == s.getSupplier() && s.getThirdCountryTransfer() != null)
						.map(s -> s.getThirdCountryTransfer().getMessage())
						.findAny()
						.orElse("Nej");
				return new SupplierAssetListDTO(
						a.getId(),
						a.getName(),
						supplier.getId(),
						null,
						thirdCountry,
						null,
						true
				);
			}
			return null;
		}).filter(Objects::nonNull);

		return Stream.concat(assetWithMappingsStream, assetRelatedStream)
				.sorted(Comparator.comparing(SupplierAssetListDTO::assetName))
				.toList();
	}

    @RequireDeleteAllOrUser
    @DeleteMapping("{id}")
	@ResponseStatus(value = HttpStatus.OK)
	@Transactional
	public void supplierDelete(@PathVariable final Long id) {
        final Supplier supplier = supplierService.get(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        final List<Task> tasks = taskService.findRelatedTasks(supplier, t -> t.getTaskType() == TaskType.CHECK);
        taskService.deleteAll(tasks);
        supplierService.delete(supplier);
	}

	@RequireReadOwnerOnly
	@GetMapping("form")
	public String form(final Model model, @RequestParam(name = "id", required = false) final Long id) {
		if (id == null ? !SecurityUtil.isOperationAllowed(Roles.CREATE_ALL) : !SecurityUtil.canUpdateAllOrUser()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		if (id == null) {
			model.addAttribute("supplier", new Supplier());
			model.addAttribute("formId", "createForm");
			model.addAttribute("formTitle", "Ny leverandør");
		} else {
			final Supplier supplier = supplierService.get(id)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			model.addAttribute("supplier", supplier);
			model.addAttribute("formId", "editForm");
			model.addAttribute("formTitle", "Rediger leverandør");
		}
		return "suppliers/form";
	}

	@RequireReadOwnerOnly
	@Transactional
	@PostMapping("form")
	public String formPost(@ModelAttribute final Supplier supplier) {
		if (supplier.getId() == null ? !SecurityUtil.isOperationAllowed(Roles.CREATE_ALL) : !SecurityUtil.canUpdateAllOrUser()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		// Validate lengths
		if (supplier.getName() == null || supplier.getName().trim().isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Navn er påkrævet");
		}
		if (supplier.getName().length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Navn må maks være 255 tegn");
		}
		if (supplier.getCvr() != null && supplier.getCvr().length() > 10) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CVR må maks være 10 tegn");
		}
		if (supplier.getZip() != null && supplier.getZip().length() > 10) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Postnummer må maks være 10 tegn");
		}
		if (supplier.getCity() != null && supplier.getCity().length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "By må maks være 255 tegn");
		}
		if (supplier.getAddress() != null && supplier.getAddress().length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adresse må maks være 255 tegn");
		}
		if (supplier.getCountry() != null && supplier.getCountry().length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Land må maks være 255 tegn");
		}
		if (supplier.getContact() != null && supplier.getContact().length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kontaktperson må maks være 255 tegn");
		}
		if (supplier.getPhone() != null && supplier.getPhone().length() > 50) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Telefon må maks være 50 tegn");
		}
		if (supplier.getEmail() != null && supplier.getEmail().length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email må maks være 255 tegn");
		}

		if (supplier.getId() != null) {
			final Supplier existingSupplier = supplierService.get(supplier.getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

			existingSupplier.setName(supplier.getName());
			existingSupplier.setStatus(supplier.getStatus());
			existingSupplier.setCvr(supplier.getCvr());
			existingSupplier.setZip(supplier.getZip());
			existingSupplier.setCity(supplier.getCity());
			existingSupplier.setAddress(supplier.getAddress());
			existingSupplier.setContact(supplier.getContact());
			existingSupplier.setPhone(supplier.getPhone());
			existingSupplier.setEmail(supplier.getEmail());
			existingSupplier.setCountry(supplier.getCountry());
			existingSupplier.setPersonalInfo(supplier.isPersonalInfo());
			existingSupplier.setDataProcessor(supplier.isDataProcessor());
			existingSupplier.setDescription(supplier.getDescription());
			supplierService.save(existingSupplier);
		} else {
			supplierService.save(supplier);
		}

		return "redirect:/suppliers";
	}

	@RequireUpdateAllOrUser
	@Transactional
	@PostMapping(value = "edit", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
	public String descriptionPost(@RequestParam("id") final String id,
			@RequestParam("description") final String description,
			@RequestParam("status") final SupplierStatus status,
			@RequestParam("zip") final String zip,
			@RequestParam("city") final String city,
			@RequestParam("address") final String address,
			@RequestParam("country") final String country,
			@RequestParam("cvr") final String cvr,
			@RequestParam("contact") final String contact) {

		// Validate lengths
		if (cvr != null && cvr.length() > 10) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CVR må maks være 10 tegn");
		}
		if (zip != null && zip.length() > 10) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Postnummer må maks være 10 tegn");
		}
		if (city != null && city.length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "By må maks være 255 tegn");
		}
		if (address != null && address.length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adresse må maks være 255 tegn");
		}
		if (country != null && country.length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Land må maks være 255 tegn");
		}
		if (contact != null && contact.length() > 255) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kontakt må maks være 255 tegn");
		}

		final Supplier supplier = supplierService.get(Long.valueOf(id))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		supplier.setDescription(description);
		supplier.setStatus(status);
		supplier.setCvr(cvr);
		supplier.setZip(zip);
		supplier.setCity(city);
		supplier.setAddress(address);
		supplier.setCountry(country);
		supplier.setContact(contact);
		supplierService.save(supplier);

		return "redirect:/suppliers/" + id;
	}

}
