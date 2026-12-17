package dk.digitalidentity.controller.api;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

@SecurityScheme(name = "ApiKey",
    description = "Simple API key authentication",
    type = SecuritySchemeType.APIKEY,
    paramName = "ApiKey",
    in = SecuritySchemeIn.HEADER,
    scheme = "ApiKeyAuth"
)
@OpenAPIDefinition(
    info = @Info(
        title = "OS2compliance API",
        version = "1.0",
        description = """
            Each API key is a system of its own. What it creates or changes without On-Behalf-Of is shown as created and last changed by the key's name.
            Under Administration > Integrationer an administrator can give the system an icon, block its key and renew it.

            **Fields your system maintains on an asset**

            Send `maintainedFields` when creating or updating an asset, listing the fields on its general tab that your system maintains.
            They are locked in OS2compliance, so users cannot change them, and are marked with your system's icon
            with the text "Vedligeholdes i *name* – rettes dér". Left out on update, the fields are kept.
            A field not listed is released, and an empty list releases them all.
            Blocking or renewing the key keeps the fields locked, and deleting it releases them.

            A field has only one owner. `lockedFields` lists the fields another system maintains on the asset, OS2kitos included:
            send them back as read. An update that changes or maintains one of them is rejected with 422, naming the fields in `lockedFields`.
            """,
        license = @License(name = "Mozilla Public License Version 2.0", url = "https://www.mozilla.org/en-US/MPL/2.0/"),
        contact = @Contact(url = "https://www.digital-identity.dk/", name = "Digital Identity ApS", email = "kontakt@digital-identity.dk")
    ),
    security = @SecurityRequirement(name = "ApiKey")
)
public class ApiDoc {
}
