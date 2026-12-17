package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireNoSection;
import dk.digitalidentity.service.ApiClientService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.concurrent.TimeUnit;

// Any user may see an icon, as it only shows which system maintains a field
@Controller
@RequireNoSection
@RequestMapping("apiclients")
@RequiredArgsConstructor
public class ApiClientIconController {
	private final ApiClientService apiClientService;

	@RequireReadOwnerOnly
	@GetMapping("{id}/icon")
	public ResponseEntity<byte[]> icon(@PathVariable final long id) {
		return apiClientService.icon(id)
				.map(icon -> ResponseEntity.ok()
						.contentType(ApiClientService.iconType(icon)
								.orElseThrow(() -> new IllegalStateException("The icon of API client " + id + " is neither PNG nor JPEG")))
						// The URL changes with the icon
						.cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePrivate())
						.body(icon))
				.orElse(ResponseEntity.notFound().build());
	}
}
