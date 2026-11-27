package dk.digitalidentity.controller.rest;

import com.fasterxml.jackson.annotation.JsonFormat;
import dk.digitalidentity.dao.ChoiceDPIADao;
import dk.digitalidentity.event.EmailEvent;
import dk.digitalidentity.model.dto.DPIAExportDTO;
import dk.digitalidentity.model.dto.PageDTO;
import dk.digitalidentity.model.dto.TagDTO;
import dk.digitalidentity.model.dto.enums.AllowedAction;
import dk.digitalidentity.model.dto.excel.EntityListItemDTO;
import dk.digitalidentity.model.dto.excel.EntityListRequest;
import dk.digitalidentity.model.dto.excel.ExcelExportRequest;
import dk.digitalidentity.model.dto.excel.ExportMetadataDTO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DPIAReport;
import dk.digitalidentity.model.entity.DPIAResponseSection;
import dk.digitalidentity.model.entity.DPIAResponseSectionAnswer;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import dk.digitalidentity.model.entity.DataProtectionImpactAssessmentScreening;
import dk.digitalidentity.model.entity.DataProtectionImpactScreeningAnswer;
import dk.digitalidentity.model.entity.EmailTemplate;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.S3Document;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.DPIAReportReportApprovalStatus;
import dk.digitalidentity.model.entity.enums.DPIAScreeningConclusion;
import dk.digitalidentity.model.entity.enums.EmailTemplatePlaceholder;
import dk.digitalidentity.model.entity.enums.EmailTemplateType;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentReportApprovalStatus;
import dk.digitalidentity.model.entity.grid.DPIAGrid;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireCreateAll;
import dk.digitalidentity.security.annotations.crud.RequireCreateOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireDeleteOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireDPIA;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.DPIAResponseSectionAnswerService;
import dk.digitalidentity.service.DPIAResponseSectionService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.DPIATemplateQuestionService;
import dk.digitalidentity.service.DPIATemplateSectionService;
import dk.digitalidentity.service.EmailTemplateService;
import dk.digitalidentity.service.ExcelExportHelperService;
import dk.digitalidentity.service.OrganisationService;
import dk.digitalidentity.service.S3DocumentService;
import dk.digitalidentity.service.S3Service;
import dk.digitalidentity.service.SecurityUserService;
import dk.digitalidentity.service.UserService;
import dk.digitalidentity.service.tag.TagService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.htmlcleaner.BrowserCompactXmlSerializer;
import org.htmlcleaner.CleanerProperties;
import org.htmlcleaner.HtmlCleaner;
import org.htmlcleaner.TagNode;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;


@Slf4j
@RestController
@RequestMapping("rest/dpia")
@RequireDPIA
@RequiredArgsConstructor
public class DPIARestController {
	private final DPIAService dpiaService;
	private final ChoiceDPIADao choiceDPIADao;
    private final AssetService assetService;
	private final DPIATemplateQuestionService dpiaTemplateQuestionService;
	private final DPIATemplateSectionService dpiaTemplateSectionService;
	private final DPIAResponseSectionService dpiaResponseSectionService;
	private final DPIAResponseSectionAnswerService dpiaResponseSectionAnswerService;
	private final UserService userService;
	private final S3Service s3Service;
	private final S3DocumentService s3DocumentService;
	private final EmailTemplateService emailTemplateService;
	private final Environment environment;
	private final ApplicationEventPublisher eventPublisher;
	private final OrganisationService organisationService;
	private final ExcelExportHelperService excelExportHelperService;
	private final SecurityUserService securityUserService;

	public record DPIAListDTO(
			long id,
			String name,
			String responsibleUserName,
			String responsibleOUName,
			LocalDate userUpdatedDate,
			int taskCount,
			String reportApprovalStatus,
			DPIAScreeningConclusion screeningConclusion,
			Boolean isExternal,
			List<TagDTO> tags,
			Set<AllowedAction> allowedActions) {
	}

	@RequireReadOwnerOnly
	@PostMapping("list")
	public Object list(
			@RequestParam(value = "page", defaultValue = "0") int page,
			@RequestParam(value = "limit", defaultValue = "50") int limit,
			@RequestParam(value = "order", required = false) String sortColumn,
			@RequestParam(value = "dir", defaultValue = "ASC") String sortDirection,
			@RequestParam Map<String, String> filters
	) throws IOException {
		User user = securityUserService.getCurrentUserOrThrow();
		String userUuid = user.getUuid();

		// Normal mode - return paginated JSON
		Page<DPIAGrid> dpiaGrids = dpiaService.getDPIAs(sortColumn, sortDirection, filters, page, limit, user);

		Set<Long> entityIds = dpiaGrids.getContent().stream().map(DPIAGrid::getId).collect(Collectors.toSet());
		Map<Long, Tag> tagsById = dpiaService.findTagsByEntityIds(entityIds).stream()
				.collect(Collectors.toMap(Tag::getId, t -> t, (a, b) -> b));

		assert dpiaGrids != null;

		List<DPIAListDTO> dtos = mapToListDTO(dpiaGrids, userUuid, tagsById);
		return new PageDTO<>(dpiaGrids.getTotalElements(), dtos);
	}

	@RequireDeleteOwnerOnly
	@DeleteMapping("delete/{id}")
	@ResponseStatus(value = HttpStatus.OK)
	@Transactional
	public void delete(@PathVariable final Long id) {
		final DPIA dpia = dpiaService.findOptional(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!(SecurityUtil.isOperationAllowed(Roles.DELETE_ALL) || (SecurityUtil.isOperationAllowed(Roles.DELETE_OWNER_ONLY) && dpiaService.isResponsibleFor(dpia)))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		dpiaService.delete(dpia.getId());
	}

	public record DPIAScreeningUpdateDTO(Long dpiaId, String answer, String choiceIdentifier) {
	}

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("screening/update")
	public ResponseEntity<HttpStatus> dpia(@RequestBody final DPIAScreeningUpdateDTO dpiaScreeningUpdateDTO) {
		final DPIA dpia = dpiaService.find(dpiaScreeningUpdateDTO.dpiaId);

		if (!dpiaService.isEditable(dpia)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		final DataProtectionImpactAssessmentScreening dpiaScreening = dpia.getDpiaScreening();

		final DataProtectionImpactScreeningAnswer foundAnswer = dpiaScreening.getDpiaScreeningAnswers().stream()
				.filter(a -> a.getChoice().getIdentifier().equalsIgnoreCase(dpiaScreeningUpdateDTO.choiceIdentifier))
				.findFirst()
				.orElseGet(() -> {
					final DataProtectionImpactScreeningAnswer newAnswer = DataProtectionImpactScreeningAnswer.builder()
							.assessment(dpiaScreening)
							.choice(choiceDPIADao.findByIdentifier(dpiaScreeningUpdateDTO.choiceIdentifier).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)))
							.build();
					dpiaScreening.getDpiaScreeningAnswers().add(newAnswer);
					return newAnswer;
				});
		foundAnswer.setAnswer(dpiaScreeningUpdateDTO.answer);

		//calculate and set new screening conclusion
		dpiaScreening.setConclusion(dpiaService.calculateScreeningConclusion(dpiaScreening.getDpiaScreeningAnswers()));

		return new ResponseEntity<>(HttpStatus.OK);
	}

    public record CommentUpdateDTO(Long dpiaId, String comment){}
	@RequireUpdateOwnerOnly
    @PostMapping("comment/update")
    public ResponseEntity<HttpStatus> updateDPIAComment(@RequestBody final CommentUpdateDTO commentUpdateDTO) {
        final DPIA dpia = dpiaService.find(commentUpdateDTO.dpiaId);
        final List<Asset> assets = dpia.getAssets();

		if (!dpiaService.isEditable(dpia)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        dpia.setComment(commentUpdateDTO.comment);
		dpiaService.save(dpia);

        return new ResponseEntity<>(HttpStatus.OK);
    }

    public record QualityAssuranceUpdateDTO (Long dpiaId, Set<String> dpiaQualityCheckValues) {}
	@RequireUpdateOwnerOnly
    @Transactional
	@PostMapping("qualityassurance/update")
	public ResponseEntity<HttpStatus> dpia(@RequestBody final QualityAssuranceUpdateDTO qualityAssuranceUpdateDTO) {
		final DPIA dpia = dpiaService.find(qualityAssuranceUpdateDTO.dpiaId);

		if (!dpiaService.isEditable(dpia)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        dpia.setChecks(qualityAssuranceUpdateDTO.dpiaQualityCheckValues);

		return new ResponseEntity<>(HttpStatus.OK);
	}

	public record CreateDPIAResponse(Long dpiaId) {}
    public record CreateDPIAFormDTO (String title, List<Long> assetIds, @JsonFormat(pattern="dd/MM-yyyy") LocalDate userUpdatedDate, String responsibleUserUuid, String responsibleOuUuid){}
	@RequireCreateOwnerOnly
    @PostMapping("create")
    public ResponseEntity<CreateDPIAResponse> createDpia (@RequestBody final  CreateDPIAFormDTO createDPIAFormDTO) throws IOException {

        final List<Asset> assets = createDPIAFormDTO.assetIds == null ? new ArrayList<>() : new ArrayList<>(assetService.findAllById(createDPIAFormDTO.assetIds));

		// uden CREATE_ALL må man kun oprette for aktiver man selv er ansvarlig for, og begrænsede brugere må slet ikke oprette
		if (!SecurityUtil.isOperationAllowed(Roles.CREATE_ALL)
				&& (!SecurityUtil.canCreateAnalysis() || assets.isEmpty() || !assets.stream().allMatch(assetService::isEditable))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		// uden aktiver er der intet aktiv-ejerskab at tjekke
		if (!assets.isEmpty() && !assetService.isEditable(assets)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        DPIA dpia = dpiaService.create(assets, createDPIAFormDTO.title, createDPIAFormDTO.userUpdatedDate, createDPIAFormDTO.responsibleUserUuid, createDPIAFormDTO.responsibleOuUuid);

        return new ResponseEntity<>(new CreateDPIAResponse(dpia.getId()), HttpStatus.OK);
    }

	public record EditDPIADTO(String title, List<Long> assetIds, @JsonFormat(pattern="dd/MM-yyyy") LocalDate userUpdatedDate, String responsibleUserUuid, String responsibleOuUuid){}
	@Transactional
	@RequireUpdateOwnerOnly
	@PostMapping("{dpiaId}/edit")
	public ResponseEntity<HttpStatus> createExternalDpia(@PathVariable Long dpiaId,  @RequestBody final EditDPIADTO editDPIADTO) {
		List<Asset> assets	= editDPIADTO.assetIds == null ? new ArrayList<>() : new ArrayList<>(assetService.findAllById(editDPIADTO.assetIds));

		DPIA dpia = dpiaService.find(dpiaId);

		if (!dpiaService.isEditable(dpia)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		// uden UPDATE_ALL må man kun tilføje aktiver man selv er ansvarlig for
		if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL)) {
			final Set<Long> currentAssetIds = dpia.getAssets().stream().map(Asset::getId).collect(Collectors.toSet());
			if (!assets.stream().filter(a -> !currentAssetIds.contains(a.getId())).allMatch(assetService::isEditable)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
		}

		dpia.setUserUpdatedDate(editDPIADTO.userUpdatedDate);
		if(!editDPIADTO.title.isBlank()) {
			dpia.setName(editDPIADTO.title);
		}
		dpia.setAssets(assets);

		if (editDPIADTO.responsibleUserUuid != null) {
			User user = userService.findByUuid(editDPIADTO.responsibleUserUuid).orElse(null);
			dpia.setResponsibleUser(user);
		}
		if (editDPIADTO.responsibleOuUuid != null) {
			OrganisationUnit ou = organisationService.get(editDPIADTO.responsibleOuUuid).orElse(null);
			dpia.setResponsibleOu(ou);
		}

		return new ResponseEntity<>(HttpStatus.OK);
	}

    public record CreateExternalDPIADTO(Long dpiaId, String title, List<Long> assetIds, String link, @JsonFormat(pattern="dd/MM-yyyy") LocalDate userUpdatedDate, String responsibleUserUuid, String responsibleOuUuid) {
    }
	@RequireCreateAll
    @PostMapping("external/create")
    public ResponseEntity<HttpStatus> createExternalDpia(@RequestBody final CreateExternalDPIADTO createExternalDPIADTO) {

        DPIA dpia = createExternalDPIADTO.dpiaId != null ? dpiaService.find(createExternalDPIADTO.dpiaId) : null;
        final List<Asset> assets = createExternalDPIADTO.assetIds != null
                ? new ArrayList<>(assetService.findAllById(createExternalDPIADTO.assetIds))
                : (dpia != null ? dpia.getAssets() : new ArrayList<>());

        if (dpia != null) {
			//Update
			// ved opdatering ligger ejerskabet på konsekvensanalysen, ikke på de aktiver der sendes med
			if (!dpiaService.isEditable(dpia)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
            dpia.setAssets(assets);
            dpia.setExternalLink(createExternalDPIADTO.link);
			dpia.setUserUpdatedDate(createExternalDPIADTO.userUpdatedDate);
			if (createExternalDPIADTO.responsibleUserUuid != null) {
				User user = userService.findByUuid(createExternalDPIADTO.responsibleUserUuid).orElse(null);
				dpia.setResponsibleUser(user);
			}
			if (createExternalDPIADTO.responsibleOuUuid != null) {
				OrganisationUnit ou = organisationService.get(createExternalDPIADTO.responsibleOuUuid).orElse(null);
				dpia.setResponsibleOu(ou);
			}
			if (createExternalDPIADTO.title != null && !createExternalDPIADTO.title.isBlank()) {
				dpia.setName(createExternalDPIADTO.title);
			}
            dpiaService.save(dpia);
        } else {
			//Create
			// uden aktiver er der intet aktiv-ejerskab at tjekke, og adgangen styres alene af @RequireCreateAll
			if (!assets.isEmpty() && !assetService.isEditable(assets)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
            dpiaService.createExternal(assets,createExternalDPIADTO.link, createExternalDPIADTO.title, createExternalDPIADTO.userUpdatedDate, createExternalDPIADTO.responsibleUserUuid, createExternalDPIADTO.responsibleOuUuid);
        }

        return new ResponseEntity<>(HttpStatus.OK);
    }

	record DPIASetFieldDTO(long id, String fieldName, String value) {}
	@RequireUpdateOwnerOnly
	@PutMapping("{dpiaId}/response/setfield")
	public void setDPIAResponseField(@RequestBody final DPIASetFieldDTO dto, @PathVariable final long dpiaId) throws IOException {
		final DPIA dpia = dpiaService.find(dpiaId);
		final List<Asset> assets = dpia.getAssets();

		if (!dpiaService.isEditable(dpia)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		switch (dto.fieldName) {
			case "selected":
				DPIAResponseSection matchSelected = dpia.getDpiaResponseSections().stream().filter(s -> s.getDpiaTemplateSection().getId() == dto.id).findAny().orElse(null);
				if (matchSelected == null) {
					matchSelected = new DPIAResponseSection();
					DPIATemplateSection dpiaTemplateSection = dpiaTemplateSectionService.findById(dto.id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
					matchSelected.setDpia(dpia);
					matchSelected.setDpiaTemplateSection(dpiaTemplateSection);
					matchSelected.setSelected(true);
					matchSelected = dpiaResponseSectionService.save(matchSelected);
					dpia.getDpiaResponseSections().add(matchSelected);
				}

				matchSelected.setSelected(Boolean.parseBoolean(dto.value));
				dpiaResponseSectionService.save(matchSelected);
				break;
			case "response":
				DPIATemplateQuestion dpiaTemplateQuestion = dpiaTemplateQuestionService.findById(dto.id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
				DPIAResponseSection matchResponseSection = dpia.getDpiaResponseSections().stream().filter(s -> s.getDpiaTemplateSection().getId() == dpiaTemplateQuestion.getDpiaTemplateSection().getId()).findAny().orElse(null);
				if (matchResponseSection == null) {
					matchResponseSection = new DPIAResponseSection();
					matchResponseSection.setDpia(dpia);
					matchResponseSection.setDpiaTemplateSection(dpiaTemplateQuestion.getDpiaTemplateSection());
					matchResponseSection.setSelected(true);
					matchResponseSection = dpiaResponseSectionService.save(matchResponseSection);
					dpia.getDpiaResponseSections().add(matchResponseSection);
				}

				DPIAResponseSectionAnswer matchResponse = matchResponseSection.getDpiaResponseSectionAnswers().stream().filter(a -> a.getDpiaTemplateQuestion().getId() == dto.id).findAny().orElse(null);
				if (matchResponse == null) {
					matchResponse = new DPIAResponseSectionAnswer();
					matchResponse.setDpiaResponseSection(matchResponseSection);
					matchResponse.setDpiaTemplateQuestion(dpiaTemplateQuestion);
					matchResponse = dpiaResponseSectionAnswerService.save(matchResponse);
					matchResponseSection.getDpiaResponseSectionAnswers().add(matchResponse);
				}

				String xhtml = toXHTML(dto.value);
				matchResponse.setResponse(xhtml);
				dpiaResponseSectionAnswerService.save(matchResponse);
				break;
			default:
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}

		assets.forEach(assetService::save);
	}

	@RequireUpdateOwnerOnly
	@PutMapping("{dpiaId}/setfield")
	public void setDPIASectionField(@RequestBody final DPIASetFieldDTO dto, @PathVariable long dpiaId) {
		final DPIA dpia = dpiaService.find(dpiaId);

		if (!dpiaService.isEditable(dpia)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		if (dto.fieldName.equals("conclusion")) {
			dpia.setConclusion(dto.value);
		} else if (dto.fieldName.equals("checkedThreatAssessmentIds")) {
			dpia.setCheckedThreatAssessmentIds(dto.value);
		}
		dpiaService.save(dpia);
	}

	/**
	 * editor does not generate valid XHTML. At least the <br/> and <img/> tags are not closed,
	 * so we need to close them, otherwise our PDF processing will fail.
	 */
	private String toXHTML(String html) throws IOException {
		CleanerProperties properties = new CleanerProperties();
		properties.setOmitXmlDeclaration(true);
		TagNode tagNode = new HtmlCleaner(properties).clean(html);

		ByteArrayOutputStream bos = new ByteArrayOutputStream();
		new BrowserCompactXmlSerializer(properties).writeToStream(tagNode, bos);

		return (bos.toString(StandardCharsets.UTF_8));
	}

	public record MailReportDTO(String message, String sendTo, boolean sign, List<String> alsoSendTo) {
	}
	@RequireCreateOwnerOnly
	@Transactional
	@PostMapping("{dpiaId}/mailReport")
	public ResponseEntity<?> mailReport(@PathVariable final long dpiaId, @RequestBody final MailReportDTO dto) throws IOException {
		final DPIA dpia = dpiaService.find(dpiaId);
		List<Asset> assets = dpia.getAssets();
		if (!dpiaService.isEditable(dpia)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		final User responsibleUser = userService.findByUuid(dto.sendTo).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Den valgte bruger kunne ikke findes, og rapporten kan derfor ikke sendes."));
		if (responsibleUser.getEmail() == null || responsibleUser.getEmail().isBlank()) {
			return new ResponseEntity<>("Den valgte bruger har ikke nogen email tilknyttet, og rapporten kan derfor ikke sendes.", HttpStatus.BAD_REQUEST);
		}

		final User user = userService.currentUser();
		S3Document s3Document = null;

		final EmailEvent emailEvent = EmailEvent.builder()
				.email(responsibleUser.getEmail())
				.build();

		byte[] byteData = assetService.getDPIAPdf(dpia);
		String uuid = UUID.randomUUID().toString();

		List<String> allRecipientEmails = new ArrayList<>();
		allRecipientEmails.add(responsibleUser.getEmail());

		if (dto.alsoSendTo != null && !dto.alsoSendTo.isEmpty()) {
			for (String userUuid : dto.alsoSendTo) {
				userService.findByUuid(userUuid).ifPresent(u -> {
					if (u.getEmail() != null && !u.getEmail().isBlank()) {
						allRecipientEmails.add(u.getEmail());
					}
				});
			}
		}

		List<Asset> savedAssets = new ArrayList<>();
		if (dto.sign) {
			DPIAReport dpiaReport = new DPIAReport();
			dpiaReport.setDpia(dpia);
			dpiaReport.setDpiaReportApprovalStatus(DPIAReportReportApprovalStatus.WAITING);
			dpiaReport.setReportApproverUuid(responsibleUser.getUuid());
			dpiaReport.setReportApproverName(responsibleUser.getName() + "(" + responsibleUser.getUserId() + ")");
			String key = s3Service.upload(uuid + ".pdf", byteData);
			s3Document = new S3Document();
			s3Document.setS3FileKey(key);
			s3Document = s3DocumentService.save(s3Document);
			dpiaReport.setDpiaReportS3Document(s3Document);
			dpia.getDpiaReports().add(dpiaReport);
			assets.forEach(asset ->
				savedAssets.add(assetService.save(asset))
			);
		}

		File pdfFile = File.createTempFile(uuid, ".pdf");
		try (FileOutputStream fos = new FileOutputStream(pdfFile)) {
			fos.write(byteData);
		}
		emailEvent.getAttachments().add(new EmailEvent.EmailAttachement(pdfFile.getAbsolutePath(),
				"Konsekvensanalyse vedr " + dpia.getName() + ".pdf"));

		final String loggedInUserName = user != null ? user.getName() : "";
		final String recipient = responsibleUser.getEmail();
		final String messageFromSender = dto.message.replace("\n", "<br/>");
		final String objectName = dpia.getName();
		EmailTemplate template = dto.sign
				? emailTemplateService.findByTemplateType(EmailTemplateType.DPIA_REPORT_TO_SIGN)
				: emailTemplateService.findByTemplateType(EmailTemplateType.DPIA_REPORT);

		if (template.isEnabled()) {
			String link = dto.sign
					? "<a href=\"" + environment.getProperty("di.saml.sp.baseUrl") + "/sign/preview/" + s3Document.getId() + "\">"
					+ environment.getProperty("di.saml.sp.baseUrl") + "/sign/view/" + s3Document.getId() + "</a>"
					: "";

			for (String recipientEmail : allRecipientEmails) {
				String title = formatTemplateString(template.getTitle(), recipientEmail, objectName, messageFromSender, loggedInUserName, link);
				String message = formatTemplateString(template.getMessage(), recipientEmail, objectName, messageFromSender, loggedInUserName, link);

				final EmailEvent emailEventForRecipient = EmailEvent.builder()
						.email(recipientEmail)
						.subject(title)
						.message(message)
						.templateType(template.getTemplateType())
						.build();

				emailEventForRecipient.getAttachments().addAll(emailEvent.getAttachments());

				eventPublisher.publishEvent(emailEventForRecipient);
			}
		} else {
			log.info("Email template with type " + template.getTemplateType() + " is disabled. Email was not sent.");
		}
		return new ResponseEntity<>(HttpStatus.OK);
	}

	private String formatTemplateString(String templateString, String recipient, String objectName, String messageFromSender, String sender, String link) {
		return templateString.replace(EmailTemplatePlaceholder.RECEIVER_PLACEHOLDER.getPlaceholder(), recipient)
				.replace(EmailTemplatePlaceholder.OBJECT_PLACEHOLDER.getPlaceholder(), objectName)
				.replace(EmailTemplatePlaceholder.MESSAGE_FROM_SENDER.getPlaceholder(), messageFromSender)
				.replace(EmailTemplatePlaceholder.SENDER.getPlaceholder(), sender)
				.replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), link);
	}

	private List<DPIAListDTO> mapToListDTO(Page<DPIAGrid> dpiaGrids, String userUuid, Map<Long, Tag> tagsById) {
		Set<DPIA> ownedAssetDPIAs = dpiaService.findByOwnedAsset(userUuid);
		return dpiaGrids.stream().map(dpia -> {
							Set<AllowedAction> allowedActions = new HashSet<>();
							boolean isAssetOwner = ownedAssetDPIAs.stream().map(DPIA::getId).anyMatch(id -> Objects.equals(id, dpia.getId()));
							boolean isRiskOwner = dpia.getResponsibleUserUuid() != null && dpia.getResponsibleUserUuid().equals(userUuid);
							boolean isSignedResponsible = dpia.getApproverUuid() != null && dpia.getApproverUuid().equals(userUuid);
							boolean isResponsible = isAssetOwner || isRiskOwner || isSignedResponsible;
							if (SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL)
									|| (isResponsible && SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY))) {
								allowedActions.add(AllowedAction.UPDATE);
							}
							if (SecurityUtil.isOperationAllowed(Roles.DELETE_ALL)
									|| (isResponsible && SecurityUtil.isOperationAllowed(Roles.DELETE_OWNER_ONLY))) {
								allowedActions.add(AllowedAction.DELETE);
							}

							return new DPIAListDTO(
									dpia.getId(),
									dpia.getName(),
									dpia.getResponsibleUserName(),
									dpia.getResponsibleOuName(),
									dpia.getUserUpdatedDate(),
									dpia.getTaskCount(),
									dpia.getReportApprovalStatus() != null ? dpia.getReportApprovalStatus().getMessage() : "",
									dpia.getScreeningConclusion(),
									dpia.isExternal(),
									TagService.toTagDTO(dpia.getTagIds(), tagsById).stream().sorted(Comparator.comparing(TagDTO::getLabel)).toList(),
									allowedActions
							);
						}
				)
				.toList();
	}

	@GetMapping("export-metadata")
	@RequireReadOwnerOnly
	public ExportMetadataDTO getExportMetadata() {
		return excelExportHelperService.getMetadata(DPIAExportDTO.class);
	}

	@PostMapping("export-entities")
	@RequireReadOwnerOnly
	public List<EntityListItemDTO> getEntitiesForExport(@RequestBody EntityListRequest request) {
		User user = securityUserService.getCurrentUserOrThrow();

		Page<DPIAGrid> dpias = dpiaService.getDPIAs(
				null,
				"ASC",
				request.getFilters(),
				0,
				Integer.MAX_VALUE,
				user
		);

		return excelExportHelperService.toEntityListItems(
				dpias.getContent(),
				DPIAGrid::getId,
				DPIAGrid::getName
		);
	}

	@PostMapping("export-custom")
	@RequireReadOwnerOnly
	public void exportCustom(
			@RequestBody ExcelExportRequest request,
			HttpServletResponse response
	) throws IOException {
		User user = securityUserService.getCurrentUserOrThrow();
		String userUuid = user.getUuid();

		List<Long> ids = request.getSelectedIds().stream()
				.map(Long::parseLong)
				.toList();
		List<DPIA> dpias = dpiaService.findByIds(ids, user);

		if (dpias.isEmpty()) {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			return;
		}

		// Get tags
		Set<Long> entityIds = dpias.stream().map(DPIA::getId).collect(Collectors.toSet());
		Map<Long, Tag> tagsById = dpiaService.findTagsByEntityIds(entityIds).stream()
				.collect(Collectors.toMap(Tag::getId, t -> t, (a, b) -> b));

		// Map to export DTOs
		List<DPIAExportDTO> dtos = dpias.stream()
				.map(dpia -> mapToDPIAExportDTO(dpia, tagsById))
				.toList();

		excelExportHelperService.exportEntities(
				DPIAExportDTO.class,
				dtos,
				request,
				response
		);
	}

	private DPIAExportDTO mapToDPIAExportDTO(DPIA dpia, Map<Long, Tag> tagsById) {
		List<TagDTO> tags = dpia.getTags().stream()
				.map(tag -> {
					Tag loadedTag = tagsById.get(tag.getId());
					if (loadedTag == null) {
						return null;
					}
					return TagDTO.builder()
							.label(loadedTag.getValue())
							.color(loadedTag.getColor().getHexCode())
							.contrast(loadedTag.getColor().getContrastHexCode())
							.build();
				})
				.filter(Objects::nonNull)
				.sorted(Comparator.comparing(TagDTO::getLabel))
				.toList();

		return DPIAExportDTO.builder()
				.id(dpia.getId())
				.name(dpia.getName())
				.responsibleUserName(dpia.getResponsibleUser() != null ? dpia.getResponsibleUser().getName() : "")
				.responsibleOuName(dpia.getResponsibleOu() != null ? dpia.getResponsibleOu().getName() : "")
				.userUpdatedDate(dpia.getUserUpdatedDate())
				.taskCount(0) // Will need to calculate this if needed
				.status(getReportApprovalStatus(dpia))
				.screeningConclusion(dpia.getDpiaScreening() != null && dpia.getDpiaScreening().getConclusion() != null
						? dpia.getDpiaScreening().getConclusion().getMessage()
						: "")
				.tags(tags)
				.build();
	}

	private String getReportApprovalStatus(DPIA dpia) {
		return dpia.getDpiaReports().stream()
				.max(Comparator.comparingLong(DPIAReport::getId))
				.map(report -> report.getDpiaReportApprovalStatus() != null
						? report.getDpiaReportApprovalStatus().getMessage()
						: ThreatAssessmentReportApprovalStatus.NOT_SENT.getMessage())
				.orElse(ThreatAssessmentReportApprovalStatus.NOT_SENT.getMessage());
	}
}
