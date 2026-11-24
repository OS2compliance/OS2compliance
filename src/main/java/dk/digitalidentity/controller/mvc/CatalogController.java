package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import dk.digitalidentity.security.annotations.crud.RequireUpdateOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireCreateOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireConfiguration;
import dk.digitalidentity.service.CatalogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Slf4j
@Controller
@RequestMapping("catalogs")
@RequireConfiguration
@RequiredArgsConstructor
public class CatalogController {
    private final CatalogService threatCatalogService;

	@RequireReadOwnerOnly
    @GetMapping
    public String riskList() {
        return "catalogs/index";
    }

	@RequireReadOwnerOnly
    @GetMapping("{identifier}")
    public String view(final Model model, @PathVariable final String identifier) {
        final ThreatCatalog threatCatalog = threatCatalogService.get(identifier)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("catalog", threatCatalog);
        return "catalogs/view";
    }

	@RequireReadOwnerOnly
    @GetMapping("threatForm")
    public String threatForm(final Model model, @RequestParam(name = "catalogIdentifier") final String catalogIdentifier, @RequestParam(name = "identifier", required = false) final String identifier) {
        final ThreatCatalog catalog = threatCatalogService.get(catalogIdentifier)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("catalog", catalog);
        if (identifier == null) {
            model.addAttribute("threat", new ThreatCatalogThreat());
            model.addAttribute("formId", "createForm");
            model.addAttribute("formTitle", "Ny trussel");
        } else {
            final ThreatCatalogThreat threat = catalog.getThreats().stream()
                .filter(t -> identifier.equals(t.getIdentifier()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("threat", threat);
            model.addAttribute("formId", "editForm");
            model.addAttribute("formTitle", "Rediger trussel");
        }
        return "catalogs/threatForm";
    }

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("threatForm")
	public String threatFormPost(@RequestParam(name = "catalogIdentifier") final String catalogIdentifier, @ModelAttribute final ThreatCatalogThreat threat) {
		final ThreatCatalog catalog = threatCatalogService.get(catalogIdentifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		final Optional<ThreatCatalogThreat> existingThreat = catalog.getThreats().stream()
				.filter(t -> StringUtils.isNotEmpty(threat.getIdentifier()) && threat.getIdentifier().equals(t.getIdentifier()))
				.findFirst();
		if (existingThreat.isPresent()) {
			threatCatalogService.updateThreat(catalog, existingThreat.get(), threat.getThreatType(), threat.getDescription());
		} else {
			threatCatalogService.createThreat(catalog, null, threat.getThreatType(), threat.getDescription());
		}
		return "redirect:/catalogs/" + catalogIdentifier;
	}

	@RequireReadOwnerOnly
    @GetMapping("form")
    public String form(final Model model, @RequestParam(name = "id", required = false) final String id) {
        model.addAttribute("action", "catalogs/form");
        if (id == null) {
            model.addAttribute("catalog", new ThreatCatalog());
            model.addAttribute("formId", "createForm");
            model.addAttribute("formTitle", "Nyt trusselskatalog");
        } else {
            final ThreatCatalog catalog = threatCatalogService.get(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("catalog", catalog);
            model.addAttribute("formId", "editForm");
            model.addAttribute("formTitle", "Rediger trusselskatalog");
        }
        return "catalogs/form";
    }

	@RequireCreateOwnerOnly
    @GetMapping("copy")
    public String copyForm(final Model model, @RequestParam(name = "id") final String id) {
        final ThreatCatalog catalog = threatCatalogService.get(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("action", "catalogs/copy");
        model.addAttribute("catalog", catalog);
        model.addAttribute("formId", "copyForm");
        model.addAttribute("formTitle", "Kopier trusselskatalog");
        return "catalogs/form";
    }

	@RequireCreateOwnerOnly
    @Transactional
    @PostMapping("form")
	public String formPost(@ModelAttribute final ThreatCatalog catalog) {
		if (StringUtils.isNotEmpty(catalog.getIdentifier())) {
			final ThreatCatalog existingCatalog = threatCatalogService.get(catalog.getIdentifier())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			threatCatalogService.updateCatalog(existingCatalog, catalog.getName(), catalog.isHidden());
		} else {
			threatCatalogService.createCatalog(null, catalog.getName(), catalog.isHidden());
		}
		return "redirect:/catalogs";
	}

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("copy")
    public String copyPost(@ModelAttribute final ThreatCatalog catalog) {
        threatCatalogService.copyToNew(catalog);
        return "redirect:/catalogs";
    }

}
