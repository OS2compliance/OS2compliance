package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.Constants;

import com.lowagie.text.DocumentException;

import dk.digitalidentity.dao.StandardTemplateDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.mapping.IncidentMapper;
import dk.digitalidentity.model.dto.IncidentDTO;
import dk.digitalidentity.model.dto.IncidentDateFilter;
import dk.digitalidentity.model.dto.IncidentQuery;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DataProcessing;
import dk.digitalidentity.model.entity.DataProcessingCategoriesRegistered;
import dk.digitalidentity.model.entity.Incident;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Setting;
import dk.digitalidentity.model.entity.StandardTemplate;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.TaskLog;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.report.ContactsView;
import dk.digitalidentity.report.DocsReportGeneratorComponent;
import dk.digitalidentity.report.IncidentsXlsView;
import dk.digitalidentity.report.ReportISO27002XlsView;
import dk.digitalidentity.report.ReportNSISXlsView;
import dk.digitalidentity.report.ReportThreatAssessmentXlsView;
import dk.digitalidentity.report.YearWheelView;
import dk.digitalidentity.report.riskimage.RiskImageService;
import dk.digitalidentity.report.riskimage.RiskImageView;
import dk.digitalidentity.report.riskimage.dto.ThreatRow;
import dk.digitalidentity.report.systemowneroverview.SystemOwnerOverviewView;
import dk.digitalidentity.report.systemowneroverview.SystemOwnerOverviewService;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireTask;
import dk.digitalidentity.security.annotations.sections.RequireStandard;
import dk.digitalidentity.security.annotations.sections.RequireRisk;
import dk.digitalidentity.security.annotations.sections.RequireDPIA;
import dk.digitalidentity.security.annotations.sections.RequireIncident;
import dk.digitalidentity.security.annotations.sections.RequireDashboard;
import dk.digitalidentity.security.annotations.sections.RequireReport;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.IncidentService;
import dk.digitalidentity.service.RegisterService;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.SettingsService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.ThreatAssessmentService;
import dk.digitalidentity.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.View;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static dk.digitalidentity.Constants.ARTICLE_30_REPORT_TEMPLATE_DOC;
import static dk.digitalidentity.Constants.ISO27001_REPORT_TEMPLATE_DOC;
import static dk.digitalidentity.Constants.RISK_ASSESSMENT_TEMPLATE_DOC;
import static dk.digitalidentity.Constants.ISO27002_REPORT_TEMPLATE_DOC;
import static dk.digitalidentity.Constants.STANDARD_TEMPLATE_DOC;
import static dk.digitalidentity.integration.kitos.KitosConstants.*;
import static dk.digitalidentity.report.DocxService.PARAM_RISK_ASSESSMENT_ID;
import static java.time.temporal.TemporalAdjusters.lastDayOfYear;

@Slf4j
@Controller
@RequireReport
@RequestMapping("reports")
@RequiredArgsConstructor
public class ReportController {
	private final RelationService relationService;
    private final StandardTemplateDao standardTemplateDao;
    private final TagDao tagDao;
    private final DocsReportGeneratorComponent docsReportGeneratorComponent;
    private final TaskService taskService;
    private final ThreatAssessmentService threatAssessmentService;
    private final AssetService assetService;
    private final IncidentService incidentService;
    private final IncidentMapper incidentMapper;
    private final DPIAService dpiaService;
	private final UserService userService;
	private final RegisterService registerService;
	private final SystemOwnerOverviewService systemOwnerOverviewService;
	private final RiskImageService riskImageService;
	private final SettingsService settingsService;
	private final ChoiceService choiceService;

	@RequireReadOwnerOnly
	@GetMapping
    public String reportList(final Model model) {
        model.addAttribute("tags", tagDao.findAll());
        return "reports/index";
    }

	// Linked from the dashboard pages, so it belongs to that module and not to the report module the class requires
	@RequireDashboard
	@RequireReadOwnerOnly
	@GetMapping("overview/systemowner")
	public ModelAndView systemOwnerOverview(final HttpServletResponse response) {

		// Validate user has access
		User currentUser = userService.currentUser();
		if (currentUser == null || !assetService.isSystemOwnerAnywhere(currentUser.getUuid())){
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		log.info("Building system owner overview spreadsheet");

		// Metadata
		response.setContentType("application/ms-excel");
		response.setHeader("Content-Disposition", "attachment; filename=\"systemejer_overblik.xls\"");

		// Build content
		Set<Asset> systemOwnerAssets = assetService.getAllForSystemOwner(currentUser.getUuid());

		Map<Asset, Set<Relatable>> assetRelations = new HashMap<>();
		for (Asset asset : systemOwnerAssets) {
			assetRelations.put(asset, new HashSet<>(relationService.findAllRelatedTo(asset))); // Always true predicate to get all tasks
		}

		// Handle tasks not related to assets, but with matching responsible user
		Set<Task> assetUnrelatedTasks = taskService.findAllUnrelatedTasksForResponsibleUser(currentUser);

		// Handle registers not related to assets, but with matching responsible user
		Set<Register> assetUnrelatedRegisters = registerService.findAllUnrelatedRegistersForResponsibleUser(currentUser);

		final Map<String, Object> model = systemOwnerOverviewService.mapToModel(assetRelations, assetUnrelatedTasks, assetUnrelatedRegisters);

		log.info("Finished collecting data, building spreadsheet");

		return new ModelAndView(new SystemOwnerOverviewView(), model);
	}

	// Linked from the incident pages, so it belongs to that module and not to the report module the class requires
	@RequireIncident
	@RequireReadOwnerOnly
    @GetMapping("incidents")
    public String incidents(final Model model,
                            @RequestParam(value = "dateField", required = false) final String dateField,
                            @RequestParam(value = "from", required = false) @DateTimeFormat(pattern = "dd/MM-yyyy") final LocalDate from,
                            @RequestParam(value = "to", required = false) @DateTimeFormat(pattern = "dd/MM-yyyy") final LocalDate to) {
        final Page<Incident> allIncidents = incidentsForReport(dateField, from, to);
        model.addAttribute("incidents", incidentMapper.toDTOs(allIncidents.getContent()));
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        return "reports/incidentReport";
    }

	// Linked from the incident pages, so it belongs to that module and not to the report module the class requires
	@RequireIncident
	@RequireReadOwnerOnly
    @GetMapping("incidents/excel")
    public ModelAndView incidentsExcel(final HttpServletResponse response,
                                       @RequestParam(value = "dateField", required = false) final String dateField,
                                       @RequestParam(value = "from", required = false) @DateTimeFormat(pattern = "dd/MM-yyyy") final LocalDate from,
                                       @RequestParam(value = "to", required = false) @DateTimeFormat(pattern = "dd/MM-yyyy") final LocalDate to) {
        final Page<Incident> allIncidents = incidentsForReport(dateField, from, to);
        final List<IncidentDTO> allIncidentDTOs = incidentMapper.toDTOs(allIncidents.getContent());
        response.setContentType("application/ms-excel");
        response.setHeader("Content-Disposition", "attachment; filename=\"Incidents.xls\"");
        final Map<String, Object> model = new HashMap<>();
        model.put("incidents", allIncidentDTOs);
        model.put("fields", incidentService.getAllFields());
        model.put("from", from);
        model.put("to", to);

        return new ModelAndView(new IncidentsXlsView(), model);
    }

    /**
     * The old limit of 1000 was low enough to hit in normal use and said nothing when it did. This one
     * is higher, and reaching it is logged, but it is deliberately not the .xls format's own ceiling of
     * 65 535: every incident is mapped through {@link IncidentMapper}, which resolves each referenced
     * user, unit, asset and supplier one lookup at a time, so the row count decides how many queries
     * the report costs. Ten thousand rows is what that mapping can carry.
     */
    private static final int MAX_REPORT_INCIDENTS = 10_000;

    /**
     * Both incident reports honour the date field and range picked on the log, which is what the
     * extract was wrong about. The grid's free text search and column filters are deliberately not
     * carried over — the reports have always covered every incident within the range.
     */
    private Page<Incident> incidentsForReport(final String dateField, final LocalDate from, final LocalDate to) {
        final IncidentQuery query = new IncidentQuery(IncidentDateFilter.parse(dateField),
            from, to, null, Map.of(), Map.of(), List.of());
        final Page<Incident> incidents = incidentService.findIncidents(query,
            PageRequest.of(0, MAX_REPORT_INCIDENTS, Sort.by(Sort.Direction.DESC, "createdAt")));
        if (incidents.getTotalElements() > incidents.getNumberOfElements()) {
            log.warn("Incident report covers {} of {} incidents, the rest is above the report row limit",
                incidents.getNumberOfElements(), incidents.getTotalElements());
        }
        return incidents;
    }

	// Linked from the risk pages, so it belongs to that module and not to the report module the class requires
	@RequireRisk
	@RequireReadOwnerOnly
	@GetMapping("/threat-assessment/{id}/excel")
	public ModelAndView exportThreatAssessmentToExcel(final HttpServletResponse response, @PathVariable("id") final Long threatAssessmentId) {
		// Fetch the ThreatAssessment
		ThreatAssessment threatAssessment = threatAssessmentService.findById(threatAssessmentId).orElse(null);

		if (threatAssessment == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ThreatAssessment not found");
		}

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"threat_assessment_" + threatAssessmentId + ".xlsx\"");

		final Map<String, Object> model = new HashMap<>();
		model.put("threatAssessment", threatAssessment);
		model.put("threatList", threatAssessmentService.buildThreatList(threatAssessment));
		model.put("showFullMeasureDescription", settingsService.getBoolean(Constants.RISK_ASSESSMENT_SHOW_FULL_MEASURE_DESCRIPTION, true));
		List<Relatable> relations = relationService.findAllRelatedTo(threatAssessment);
		model.put("relations", relations);
		Setting customOwnerSetting = settingsService.findBySettingKey(KITOS_OWNER_ROLE_SETTING_INPUT_FIELD_NAME);
		Setting customResponsibleSetting = settingsService.findBySettingKey(KITOS_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME);
		Setting customOperationSetting = settingsService.findBySettingKey(KITOS_OPERATION_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME);
		model.put("customOwnerName", customOwnerSetting != null ? customOwnerSetting.getSettingValue() : null);
		model.put("customResponsibleName", customResponsibleSetting != null ? customResponsibleSetting.getSettingValue() : null);
		model.put("customOperationName", customOperationSetting != null ? customOperationSetting.getSettingValue() : null);
		Asset riskAsset = relations.stream()
				.filter(r -> r.getRelationType() == RelationType.ASSET)
				.map(Asset.class::cast)
				.findFirst().orElse(null);
		model.put("riskAsset", riskAsset);
		Register riskRegister = relations.stream()
				.filter(r -> r.getRelationType() == RelationType.REGISTER)
				.map(Register.class::cast)
				.findFirst().orElse(null);
		model.put("riskRegister", riskRegister);
		if (riskAsset != null) {
			model.put("dataAccessPersons", Optional.ofNullable(riskAsset.getDataProcessing())
					.map(DataProcessing::getAccessWhoIdentifiers)
					.map(identifiers -> identifiers.stream()
							.map(identifier -> {
								Optional<ChoiceValue> value = choiceService.getValue(identifier);
								return value.isPresent() ? value.get().getCaption() : "Ikke udfyldt";
							})
							.collect(Collectors.joining(", ")))
					.orElse(""));
			model.put("accessCount", Optional.ofNullable(riskAsset.getDataProcessing())
					.map(DataProcessing::getAccessCountIdentifier)
					.flatMap(choiceService::getValue)
					.map(ChoiceValue::getCaption)
					.orElse("0"));

			model.put("dataCategories", Optional.ofNullable(riskAsset.getDataProcessing())
					.map(DataProcessing::getRegisteredCategories)
					.map(this::buildDataCategoriesString)
					.orElse(""));
		}
		if (riskRegister != null) {
			model.put("dataAccessPersons", Optional.ofNullable(riskRegister.getDataProcessing())
					.map(DataProcessing::getAccessWhoIdentifiers)
					.map(identifiers -> identifiers.stream()
							.map(identifier -> {
								Optional<ChoiceValue> value = choiceService.getValue(identifier);
								return value.isPresent() ? value.get().getCaption() : "Ikke udfyldt";
							})
							.collect(Collectors.joining(", ")))
					.orElse(""));

			model.put("accessCount", Optional.ofNullable(riskRegister.getDataProcessing())
					.map(DataProcessing::getAccessCountIdentifier)
					.flatMap(choiceService::getValue)
					.map(ChoiceValue::getCaption)
					.orElse(""));

			model.put("dataCategories", Optional.ofNullable(riskRegister.getDataProcessing())
					.map(DataProcessing::getRegisteredCategories)
					.map(categories -> buildDataCategoriesString(categories))
					.orElse(""));
		}
		return new ModelAndView(new ReportThreatAssessmentXlsView(), model);
	}

	@RequireReadOwnerOnly
    @GetMapping("tags")
    public String tagReport(final Model model,
                            @RequestParam(name = "tags") final List<Long> tagIds,
                            @RequestParam(value = "from", required = false) final LocalDate from,
                            @RequestParam(value = "to", required = false) final LocalDate to) {

        //Retrieves tasks and logs for each tag in query
        Set<Pair<Task, List<TaskLog>>> combinedTasksAndLogs = new HashSet<>();
        for (Long tagId : tagIds) {
            final List<Task> attributeValue = taskService.allTasksWithTag(tagId);
            final List<Pair<Task, List<TaskLog>>> tasksAndLogs = attributeValue.stream()
                .map(t -> Pair.of(t, t.getLogs().stream()
                    .sorted(Comparator.comparing(TaskLog::getCreatedAt))
                    .toList()))
                .toList();
            combinedTasksAndLogs.addAll(tasksAndLogs);
        }

        model.addAttribute("tasksAndLogs", combinedTasksAndLogs);
        model.addAttribute("from", from != null ? from : LocalDate.MIN);
        model.addAttribute("to", to != null ? to : LocalDate.MAX);
        return "reports/tagReport";
    }

	// Linked from the task pages, so it belongs to that module and not to the report module the class requires
	@RequireTask
	@RequireReadOwnerOnly
    @GetMapping("taskLog/{taskId}")
    public String taskLogReport(final Model model, @PathVariable("taskId") final Long taskId,
                                @RequestParam(value = "from", required = false) final LocalDate from,
                                @RequestParam(value = "to", required = false) final LocalDate to) {
        final Task task = taskService.findById(taskId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        final List<TaskLog> taskLogs = taskService.logsBetween(task, from, to);
        model.addAttribute("task", task);
        model.addAttribute("taskLogs", taskLogs);
        return "reports/taskLogReport";
    }

	@RequireReadOwnerOnly
    @GetMapping("yearwheel")
    public ModelAndView yearWheel(final HttpServletResponse response) {
        final LocalDate cutOff = LocalDateTime.now().minusYears(1).with(lastDayOfYear()).toLocalDate();
        final Map<Task, List<Relatable>> taskMap = taskService.findAllYearWheelTasksWithDeadlineAfter(cutOff).stream()
            .collect(Collectors.toMap(t -> t, relationService::findAllRelatedTo));

        response.setContentType("application/ms-excel");
        response.setHeader("Content-Disposition", "attachment; filename=\"Aarshjul.xls\"");
        final Map<String, Object> model = new HashMap<>();
        model.put("taskMap", taskMap);

        final List<TaskLog> taskLogs =  taskService.getLogsForTasks(taskMap.keySet().stream().toList());
        model.put("taskLogs", taskLogs);

        return new ModelAndView(new YearWheelView(), model);
    }

	// Linked from the standards pages, so it belongs to that module and not to the report module the class requires
	@RequireStandard
	@RequireReadOwnerOnly
    @GetMapping("sheet")
    public ModelAndView sheet(@RequestParam(name = "identifier", required = true) final String identifier, final HttpServletResponse response) {
        final StandardTemplate template = standardTemplateDao.findByIdentifier(identifier);
        if (template == null) {
            log.warn("StandardTemplate for identifier: " + identifier + " not found.");
            return new ModelAndView("redirect:/");
        }

        final Map<String, Object> model = new HashMap<>();
        model.put("template", template);

        response.setContentType("application/ms-excel");
        response.setHeader("Content-Disposition", "attachment; filename=\"rapport.xls\"");

        View view = null;
        switch (template.getIdentifier()) {
            case "iso27002_2022", "iso27002_2017" -> view = new ReportISO27002XlsView();
			case "nsis_2_0_2a" -> view = new ReportNSISXlsView();
            default -> throw new IllegalArgumentException("Unexpected value: " + template.getIdentifier());
        }

        return new ModelAndView(view, model);
    }

	// Linked from the standards and risk pages, so it belongs to that module and not to the report module the class requires
	@RequireStandard
	@RequireRisk
	@RequireReadOwnerOnly
    @GetMapping("word")
    public @ResponseBody ResponseEntity<?> word(@RequestParam(name = "identifier") final String identifier,
                                                @RequestParam(name = "riskId", required = false) final Long riskId,
                                                @RequestParam(name = "type", required = false, defaultValue = "WORD") String type,
                                                final HttpServletResponse response) {
		if ("article30".equals(identifier)) {
            generateDocument(response, ARTICLE_30_REPORT_TEMPLATE_DOC, "artikel30.docx", Collections.emptyMap(), false, null, null);
        } else if ("iso27001".equals(identifier)) {
            generateDocument(response, ISO27001_REPORT_TEMPLATE_DOC, "iso27001.docx", Collections.emptyMap(), false, null, null);
        } else if ("iso27002_2022".equals(identifier)) {
            generateDocument(response, ISO27002_REPORT_TEMPLATE_DOC, "iso27002.docx", Collections.emptyMap(), false, null, null);
        } else if ("risk".equals(identifier)) {
            if (type.equals("WORD")) {
                generateDocument(response, RISK_ASSESSMENT_TEMPLATE_DOC, "risikovurdering.docx",
                    Map.of(PARAM_RISK_ASSESSMENT_ID, "" + riskId), false, riskId, null);
            } else if (type.equals("PDF")) {
                generateDocument(response, RISK_ASSESSMENT_TEMPLATE_DOC, "risikovurdering.pdf",
                    Map.of(PARAM_RISK_ASSESSMENT_ID, "" + riskId), true, riskId, null);
            }
        }
		else {
			StandardTemplate template = standardTemplateDao.findByIdentifier(identifier);
			if (template != null) {
				generateDocument(response, STANDARD_TEMPLATE_DOC, (identifier + "_standard.docx"), Collections.emptyMap(), false, null, template);
			}
		}
        return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }

	// Linked from the DPIA pages, so it belongs to that module and not to the report module the class requires
	@RequireDPIA
	@RequireReadOwnerOnly
    @GetMapping("dpia")
    public @ResponseBody ResponseEntity<StreamingResponseBody> dpiaReport(@RequestParam(name = "dpiaId") final Long dpiaId,
                                                                          @RequestParam(name = "type", required = false, defaultValue = "PDF") String type,
                                                                          final HttpServletResponse response) throws IOException {
        DPIA dpia = dpiaService.find(dpiaId);

		final String filename = "konsekvensanalyse vedr " + sanitizeFileName(dpia.getName());

        if (type.equals("PDF")) {
            byte[] byteData = assetService.getDPIAPdf(dpia);
            response.setHeader("Content-Disposition", "attachment; filename=\"konsekvensanalyse vedr " + sanitizeFileName(dpia.getName()) + ".pdf\"");
            response.setContentType("application/pdf");
            response.getOutputStream().write(byteData);
            response.flushBuffer();
        } else if (type.equals("ZIP")) {
            return ResponseEntity.ok().header("Content-Disposition", "attachment; filename=\"konsekvensanalyse vedr " + sanitizeFileName(dpia.getName()) + ".zip\"")
                .body(out -> {
                        var zipOutputStream = new ZipOutputStream(out);

                        // add dpia pdf
                        try {
                            ZipEntry dpiaFile = new ZipEntry("konsekvensanalyse vedr " + sanitizeFileName(dpia.getName()) + ".pdf");
                            zipOutputStream.putNextEntry(dpiaFile);
                            zipOutputStream.write(assetService.getDPIAPdf(dpia));
                        } catch (DocumentException e) {
                            log.warn("Could not generate pdf for dpia for asset with id " + dpia.getId() + ". Exeption: "
                                + e.getMessage());
                        }

                        // Add pdfs for selected threatAssessment
                        if (dpia.getCheckedThreatAssessmentIds() != null) {
                            String[] selectedIds = dpia.getCheckedThreatAssessmentIds().split(",");
                            for (String threatAssessmentIdAsString : selectedIds) {
                                long threatAssessmentId = Long.parseLong(threatAssessmentIdAsString);
                                ThreatAssessment threatAssessment = threatAssessmentService.findById(threatAssessmentId).orElse(null);
                                if (threatAssessment != null) {
                                    try {
                                        ZipEntry file = new ZipEntry("risikovurdering " + sanitizeFileName(threatAssessment.getName()) + ".pdf");
                                        zipOutputStream.putNextEntry(file);
                                        zipOutputStream.write(threatAssessmentService.getThreatAssessmentPdf(threatAssessment));
                                    } catch (DocumentException e) {
                                        log.warn("Could not generate pdf for threat assessment with id " + threatAssessmentId + ". Exeption: "
                                            + e.getMessage());
                                    }
                                }
                            }
                        }

                        zipOutputStream.close();
                    }
                );
        } else if (type.equals("DOCX")) {
			try {
			ByteArrayOutputStream data = assetService.getDPIADocx(dpia);

			return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + ".docx\"")
				.contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
				.body(outputStream -> {
					data.writeTo(outputStream);
				});
			} catch(IOException e) {
				log.error("Failed to convert DPIA to docx", e);
				return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
			}
		}

        return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }

	// Linked from the DPIA pages, so it belongs to that module and not to the report module the class requires
	@RequireDPIA
	@RequireReadOwnerOnly
    @GetMapping("dpia/screening")
    public @ResponseBody ResponseEntity<StreamingResponseBody> dpiaScreeningReport(@RequestParam(name = "dpiaId") final Long dpiaId,
                                                                          @RequestParam(name = "type", required = false, defaultValue = "PDF") String type,
                                                                          final HttpServletResponse response) throws IOException {
        DPIA dpia = dpiaService.find(dpiaId);
        if (type.equals("PDF")) {
            byte[] byteData = assetService.getDPIAScreeningPdf(dpia);
            response.setHeader("Content-Disposition", "attachment; filename=\"screening vedr " + sanitizeFileName(dpia.getName()) + ".pdf\"");
            response.setContentType("application/pdf");
            response.getOutputStream().write(byteData);
            response.flushBuffer();
        } else if (type.equals("ZIP")) {
            return ResponseEntity.ok().header("Content-Disposition", "attachment; filename=\"konsekvensanalyse vedr " + sanitizeFileName(dpia.getName()) + ".zip\"")
                .body(out -> {
                        var zipOutputStream = new ZipOutputStream(out);

                        // add dpia pdf
                        try {
                            ZipEntry dpiaFile = new ZipEntry("screening vedr " + sanitizeFileName(dpia.getName()) + ".pdf");
                            zipOutputStream.putNextEntry(dpiaFile);
                            zipOutputStream.write(assetService.getDPIAScreeningPdf(dpia));
                        } catch (DocumentException e) {
                            log.warn("Could not generate pdf for dpia for asset with id " + dpia.getId() + ". Exeption: "
                                + e.getMessage());
                        }

                        // Add pdfs for selected threatAssessment
                        if (dpia.getCheckedThreatAssessmentIds() != null) {
                            String[] selectedIds = dpia.getCheckedThreatAssessmentIds().split(",");
                            for (String threatAssessmentIdAsString : selectedIds) {
                                long threatAssessmentId = Long.parseLong(threatAssessmentIdAsString);
                                ThreatAssessment threatAssessment = threatAssessmentService.findById(threatAssessmentId).orElse(null);
                                if (threatAssessment != null) {
                                    try {
                                        ZipEntry file = new ZipEntry("risikovurdering " + sanitizeFileName(threatAssessment.getName()) + ".pdf");
                                        zipOutputStream.putNextEntry(file);
                                        zipOutputStream.write(threatAssessmentService.getThreatAssessmentPdf(threatAssessment));
                                    } catch (DocumentException e) {
                                        log.warn("Could not generate pdf for threat assessment with id " + threatAssessmentId + ". Exeption: "
                                            + e.getMessage());
                                    }
                                }
                            }
                        }

                        zipOutputStream.close();
                    }
                );
        }

        return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }


	@RequireReadOwnerOnly
	@GetMapping("riskimage")
	public ModelAndView getRiskImageReport(
			final HttpServletResponse response,
			@RequestParam List<String> includedTypes,
			@RequestParam(required = false) List<String> latestOnly,
			@RequestParam  @DateTimeFormat(pattern = "dd/MM-yyyy") LocalDate fromDate,
			@RequestParam  @DateTimeFormat(pattern = "dd/MM-yyyy")LocalDate toDate,
			@RequestParam(required = false) List<Criticality> criticalities,
			@RequestParam(required = false, defaultValue = "false") boolean sociallyCriticalOnly,
			@RequestParam(required = false) List<String> departments) {

		// Validate
		if (fromDate == null && toDate == null) {
			throw new IllegalArgumentException("fromDate and toDate must be provided");
		}

		// Metadata
		response.setContentType("application/ms-excel");
		response.setHeader("Content-Disposition", "attachment; filename=\"risikobillede.xlsx\"");

		Set<ThreatAssessment> relevantThreatAssessments = riskImageService.findRelevantThreatAssessments(includedTypes, latestOnly, fromDate, toDate,
				criticalities, sociallyCriticalOnly, departments);

		List<ThreatRow> threats = riskImageService.mapToRows(relevantThreatAssessments);

		final Map<String, Object> model = new HashMap<>();
		model.put("threats", threats);

		return new ModelAndView(new RiskImageView(), model);
	}

	@RequireReadOwnerOnly
	@GetMapping("contacts")
	public ModelAndView contacts(final HttpServletResponse response) {
		response.setContentType("application/ms-excel");
		response.setHeader("Content-Disposition", "attachment; filename=\"Kontakter.xls\"");
		final Map<String, Object> model = new HashMap<>();
		model.put("assets", assetService.getAllForContactsReport(SecurityUtil.getLoggedInUserUuid()));

		return new ModelAndView(new ContactsView(), model);
	}



    private void generateDocument(final HttpServletResponse response, final String inputFilename, final String outputFilename,
                                  final Map<String, String> parameters, final boolean toPDF, Long riskId, StandardTemplate template) throws ResponseStatusException {
        try {
            final long start = System.currentTimeMillis();
            if (toPDF) {
                ThreatAssessment threatAssessment = threatAssessmentService.findById(riskId).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "ThreatAssessment not found"));
                byte[] byteData = threatAssessmentService.getThreatAssessmentPdf(threatAssessment);
                response.setHeader("Content-Disposition", "attachment; filename=\"" + outputFilename + "\"");
                response.setContentType("application/pdf");
                response.getOutputStream().write(byteData);
                response.flushBuffer();
            } else {
				try (final XWPFDocument myDocument = docsReportGeneratorComponent.generateDocument(inputFilename, parameters, template)) {
                    response.setHeader("Content-Disposition", "attachment; filename=\"" + outputFilename + "\"");
                    response.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
                    myDocument.write(response.getOutputStream());
                    response.flushBuffer();
                }
            }
            final long end = System.currentTimeMillis();
            log.info("Elapsed Time in milliseconds: " + (end - start));
        } catch (final IOException e) {
            log.error("Unable to generate document. ", e);
        }
    }

	private String buildDataCategoriesString(List<DataProcessingCategoriesRegistered> registeredCategories) {
		if (registeredCategories == null) {
			return "";
		}

		return registeredCategories.stream()
				.map(cat -> {
					Optional<ChoiceValue> title = choiceService.getValue(cat.getPersonCategoriesRegisteredIdentifier());
					if (title.isEmpty()) {
						return null;
					}

					List<String> types = Optional.ofNullable(cat.getPersonCategoriesInformationIdentifiers())
							.map(identifiers -> identifiers.stream()
									.map(type -> choiceService.getValue(type).map(ChoiceValue::getCaption).orElse(null))
									.filter(Objects::nonNull)
									.toList())
							.orElse(List.of());

					return title.get().getCaption() + ": " + String.join(", ", types);
				})
				.filter(Objects::nonNull)
				.collect(Collectors.joining(" : "));
	}

	private String sanitizeFileName(String fileName) {
		if (fileName == null || fileName.isBlank()) {
			return "";
		}

		String sanitized = fileName
				.replaceAll("[^\\w\\s()\\-]", "_")
				.trim();

		if (sanitized.isBlank()) {
			return "";
		}

		return sanitized;

	}

}
