package dk.digitalidentity.controller.mvc.Admin;

import dk.digitalidentity.security.annotations.sections.RequireAdmin;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequireAdmin
@RequestMapping("developer")
public class DeveloperController {

	@GetMapping("datamodel")
	public String dataModel() {
		return "developer/datamodel";
	}
}
