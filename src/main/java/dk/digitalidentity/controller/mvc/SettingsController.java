package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.Constants;
import dk.digitalidentity.config.OS2complianceConfiguration;
import dk.digitalidentity.event.RiskCalculationChangedEvent;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.model.dto.SettingsDTO;
import dk.digitalidentity.model.dto.enums.KitosField;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAll;
import dk.digitalidentity.security.annotations.sections.RequireSettings;
import dk.digitalidentity.model.entity.enums.modules.FieldModule;
import dk.digitalidentity.service.FieldVisibilityService;
import dk.digitalidentity.service.KitosService;
import dk.digitalidentity.service.SettingsService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Controller
@RequestMapping("settings")
@RequireSettings
@RequiredArgsConstructor
public class SettingsController {
    private final SettingsService settingsService;
    private final HttpServletRequest httpServletRequest;
    private final KitosService kitosService;
    private final OS2complianceConfiguration configuration;
	private final ApplicationEventPublisher eventPublisher;
	private final FieldVisibilityService fieldVisibilityService;

	@RequireUpdateAll
    @Transactional
    @GetMapping("form")
    public String form(final Model model) {
        final SettingsDTO settings = new SettingsDTO();
        settings.addList(settingsService.getByEditable());
        model.addAttribute("settings", settings);
		model.addAttribute("page", getParentType(httpServletRequest.getHeader("Referer")));
		model.addAttribute("customSystemOwnerInput", settings.getSettingsList().stream().filter(setting -> Objects.equals(setting.getSettingKey(), KitosConstants.KITOS_OWNER_ROLE_SETTING_INPUT_FIELD_NAME)).findFirst().orElse(null));
		model.addAttribute("customSystemResponsibleInput", settings.getSettingsList().stream().filter(setting -> Objects.equals(setting.getSettingKey(), KitosConstants.KITOS_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME)).findFirst().orElse(null));
		model.addAttribute("customSystemOperationResponsibleInput", settings.getSettingsList().stream().filter(setting -> Objects.equals(setting.getSettingKey(), KitosConstants.KITOS_OPERATION_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME)).findFirst().orElse(null));
		boolean kitosEnabled = configuration.getIntegrations().getKitos().isEnabled();
		model.addAttribute("kitosEnabled", kitosEnabled);
		model.addAttribute("dbsEnabled", configuration.getIntegrations().getDbs().isEnabled());
		model.addAttribute("fieldModules", FieldModule.values());
		model.addAttribute("hiddenFieldKeys", Arrays.stream(FieldModule.values())
				.collect(Collectors.toMap(FieldModule::name, fieldVisibilityService::getStoredHiddenKeys)));
		if (kitosEnabled) {
			model.addAttribute("kitosRoles", kitosService.kitosRoles());

			List<KitosField> fields = Arrays.asList(KitosField.values());
			model.addAttribute("kitosFieldsForAssetLinkSource", fields.stream().filter(f -> f.getForField().equals(KitosConstants.KITOS_FIELDS_ASSET_LINK_SOURCE)).collect(Collectors.toSet()));
			model.addAttribute("kitosFieldsForContractDate", fields.stream().filter(f -> f.getForField().equals(KitosConstants.KITOS_FIELDS_CONTRACT_DATE)).collect(Collectors.toSet()));
			model.addAttribute("kitosFieldsForContractEnd", fields.stream().filter(f -> f.getForField().equals(KitosConstants.KITOS_FIELDS_CONTRACT_END)).collect(Collectors.toSet()));
			model.addAttribute("kitosEnableItSystemSync", fields.stream().filter(f -> KitosConstants.KITOS_ENABLE_SYNC_ITSYSTEMS.equals(f.getForField())).collect(Collectors.toSet()));
		}

        return "fragments/settings";
    }

    @RequireUpdateAll
    @Transactional
    @PostMapping("update")
    public String update(@ModelAttribute final SettingsDTO settings,
						 @RequestParam(name = "fieldModule", required = false) final List<String> fieldModules,
						 @RequestParam(name = "shownField", required = false) final List<String> shownFields) {
        if (!settings.settingsList.isEmpty()) {
        //For notifications, change null values to "false", to ensure changes are not dropped
        settings.getSettingsList()
            .forEach(setting -> {
                if (setting.getSettingValue() == null && setting.getAssociation() != null
						&& (setting.getAssociation().equals("notification") || setting.getAssociation().equals("risk") || setting.getAssociation().equals("assetsync"))) {
                    setting.setSettingValue("false");
                }
				if (setting.getSettingKey() != null && setting.getSettingKey().equals(Constants.ALLOW_MULTIPLE_RESPONSIBLE_ON_TASKS) && setting.getSettingValue() != null) {
					if (setting.getSettingValue().equals("true") || setting.getSettingValue().equals("false")) {
						settingsService.updateAllowMultipleResponsible(Boolean.parseBoolean(setting.getSettingValue()));
					}
				}
            });
            settings.settingsList.removeIf(x -> Objects.isNull(x.getSettingValue()) || x.getSettingValue().isEmpty());
			boolean riskSettingsChanged = settings.settingsList.stream()
					.filter(s -> Constants.RISK_MATRIX_USE_RESIDUAL.equals(s.getSettingKey())
							|| Constants.RISK_ASSESSMENT_USE_RESIDUAL.equals(s.getSettingKey())
							|| "scale".equals(s.getSettingKey())
					)
					.anyMatch(s -> settingsService.settingChanged(s.getSettingKey(), s.getSettingValue()));
			final var res = settingsService.saveAll(settings.settingsList);
			if (riskSettingsChanged) {
				eventPublisher.publishEvent(new RiskCalculationChangedEvent());
			}
        }
        saveFieldVisibility(fieldModules, shownFields);
        return "redirect:" + httpServletRequest.getHeader("Referer");
    }

	/**
	 * The "Felter" section sends one fieldModule per module shown in the form and a shownField "MODULE.key"
	 * per checked box. Unchecked boxes are not sent, so the module list tells which modules to save -
	 * also when every box in a module is unchecked.
	 */
	private void saveFieldVisibility(final List<String> fieldModules, final List<String> shownFields) {
		if (fieldModules == null) {
			return;
		}
		final List<String> shown = shownFields == null ? List.of() : shownFields;
		try {
			for (final String moduleName : fieldModules) {
				final FieldModule module = FieldModule.valueOf(moduleName);
				final String prefix = module.name() + ".";
				fieldVisibilityService.setShownKeys(module, shown.stream()
						.filter(s -> s.startsWith(prefix))
						.map(s -> s.substring(prefix.length()))
						.collect(Collectors.toSet()));
			}
		}
		catch (final IllegalArgumentException e) {
			// Only reachable with a tampered form: unknown module or field, or a locked field
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
		}
	}

    private String getParentType(final String url) {
        if (url.contains("standards")) return "standards";
        if (url.contains("registers")) return "registers";
        if (url.contains("assets")) return "assets";
        if (url.contains("suppliers")) return "suppliers";
        if (url.contains("risks")) return "risks";
        if (url.contains("documents")) return "documents";
        if (url.contains("tasks")) return "tasks";
        if (url.contains("reports")) return "reports";

        return "";
    }
}
