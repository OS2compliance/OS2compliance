package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.security.annotations.sections.RequireIncident;
import dk.digitalidentity.security.annotations.sections.RequireConfiguration;
import dk.digitalidentity.event.IncidentFieldsUpdatedEvent;
import dk.digitalidentity.model.entity.Incident;
import dk.digitalidentity.model.entity.IncidentField;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireUpdateOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireCreateOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadAll;
import dk.digitalidentity.service.IncidentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Controller
@RequestMapping("incidents")
@RequireIncident
@RequiredArgsConstructor
public class IncidentController {
    private final IncidentService incidentService;
    private final ApplicationEventPublisher eventPublisher;

	@RequireReadAll
    @GetMapping("logs")
    public String incidentLog(Model model) {

        model.addAttribute("superuser", SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL));
        return "incidents/logs/index";
    }

    @RequireReadOwnerOnly
    @RequireConfiguration
    @GetMapping("questions")
    public String incidentQuestions() {
        return "incidents/questions/index";
    }

    @RequireCreateOwnerOnly
    @RequireConfiguration
    @GetMapping("questionForm")
    public String questionForm(final Model model, @RequestParam(name = "id", required = false) Long questionId) {
        if (questionId != null) {
            model.addAttribute("formTitle", "Rediger spørgsmål");
            model.addAttribute("formId", "editForm");
            model.addAttribute("field", incidentService.findField(questionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        } else {
            model.addAttribute("formTitle", "Nyt spørgsmål");
            model.addAttribute("formId", "createForm");
            model.addAttribute("field", new IncidentField());
        }
        return "incidents/questions/form";
    }

    @RequireUpdateOwnerOnly
    @RequireConfiguration
    @PostMapping("questionForm")
    public String questionForm(@Valid @ModelAttribute final IncidentField form) {
        if (form.getId() != null) {
            final IncidentField toUpdate = incidentService.findField(form.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            toUpdate.setQuestion(form.getQuestion());
            toUpdate.setIncidentType(form.getIncidentType());
            toUpdate.setIndexColumnName(form.getIndexColumnName());
            toUpdate.setDefinedList(form.getDefinedList());
			toUpdate.setObligatoryAnswer(form.isObligatoryAnswer());
        } else {
            form.setSortKey(incidentService.nextIncidentFieldSortKey());
            incidentService.save(form);
        }
        eventPublisher.publishEvent(new IncidentFieldsUpdatedEvent());
        return "redirect:/incidents/questions";
    }

	// editing needs update-all and creating needs create-all, so the role is checked below for the case at hand
	@RequireReadAll
    @GetMapping("logForm")
    public String logForm(final Model model, @RequestParam(name = "id", required = false) final Long incidentId) {

        if (incidentId != null) {

			if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
        	model.addAttribute("superuser", true);

            final Incident incident = incidentService.findById(incidentId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("formTitle", "Rediger hændelse");
            model.addAttribute("formId", "editForm");
            model.addAttribute("incident", incident);
            // The incident responses only contains identifiers for the objects it points to, so we need to look up
            // the object to be able to show the names in the edit dialog.
            model.addAttribute("responseEntities", incidentService.lookupResponseEntities(incident));
            model.addAttribute("responseUsers", incidentService.lookupResponseUsers(incident));
            model.addAttribute("responseOrganisations", incidentService.lookupResponseOrganisations(incident));
        } else {

			if (!SecurityUtil.isOperationAllowed(Roles.CREATE_ALL)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
        	model.addAttribute("superuser", true);

            final Incident incident = new Incident();
            incidentService.addDefaultFieldResponses(incident);
            model.addAttribute("formTitle", "Ny hændelse");
            model.addAttribute("formId", "createForm");
            model.addAttribute("incident", incident);
            model.addAttribute("formToken", UUID.randomUUID().toString());
        }
        return "incidents/logs/form";
    }

	@RequireReadAll
    @GetMapping("logs/{id}")
    public String viewIncident(final Model model, @PathVariable final Long id) {
        final Incident incident = incidentService.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        model.addAttribute("incident", incident);
        // The incident responses only contains identifiers for the objects it points to, so we need to look up
        // the object to be able to show the names in the edit dialog.
        model.addAttribute("changeableIncident", (SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) || (incident.getCreator() != null && SecurityUtil.getPrincipalUuid().equals(incident.getCreator().getUuid()))));
        model.addAttribute("responseEntities", incidentService.lookupResponseEntities(incident));
        model.addAttribute("responseUsers", incidentService.lookupResponseUsers(incident));
        model.addAttribute("responseOrganisations", incidentService.lookupResponseOrganisations(incident));
        model.addAttribute("formId", "view");
        return "incidents/logs/view";
    }

	// saves both new and existing incidents: update-all for existing ones, create-all for new ones
	@RequireReadAll
    @PostMapping("log")
    public String createOrUpdateIncident(@ModelAttribute final Incident incident,
                                         @RequestParam(name = "formToken", required = false) final String formToken) {
		if (!SecurityUtil.isOperationAllowed(incident.getId() != null ? Roles.UPDATE_ALL : Roles.CREATE_ALL)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		if (!incident.isDraft() && incident.getResponses().stream().anyMatch(r ->
				r.getIncidentField().isObligatoryAnswer() && (
						(r.getAnswerText() == null || r.getAnswerText().isEmpty())
								&& r.getAnswerDate() == null
								&& (r.getAnswerElementIds() == null || r.getAnswerElementIds().isEmpty())
								&& (r.getAnswerChoiceValues() == null || r.getAnswerChoiceValues().isEmpty())
				)
		)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}

        if (incident.getId() != null) {
            return applyToExisting(incident, loadIncident(incident.getId()));
        }
        // A token whose incident has since been deleted belongs to a form that may be saved again
        final Optional<Incident> alreadyCreated = findByFormToken(formToken);
        if (alreadyCreated.isPresent()) {
            return applyToExisting(incident, alreadyCreated.get());
        }
        incident.setFormToken(formToken);
        incident.getResponses()
            .forEach(r -> r.setIncident(incident));
        final Incident saved;
        try {
            saved = incidentService.create(incident);
        } catch (final DataIntegrityViolationException e) {
            // A request running at the same time won the race for the token and created the incident
            return applyToExisting(incident, findByFormToken(formToken).orElseThrow(() -> e));
        }
        incidentService.ensureRelations(saved);
        return "redirect:/incidents/logs/" + saved.getId();
    }

    /** Writes the posted form onto an incident that already exists. */
    private String applyToExisting(final Incident posted, final Incident existing) {
        existing.setName(posted.getName());
        existing.setDraft(posted.isDraft());
        existing.getResponses().clear();
        existing.getResponses().addAll(posted.getResponses());
        existing.getResponses()
            .forEach(r -> r.setIncident(existing));
        incidentService.ensureRelations(existing);
        return "redirect:/incidents/logs/" + existing.getId();
    }

    private Incident loadIncident(final Long incidentId) {
        return incidentService.findById(incidentId).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Optional<Incident> findByFormToken(final String formToken) {
        return formToken == null ? Optional.empty() : incidentService.findByFormToken(formToken);
    }
}
