package dk.digitalidentity.security.annotations.crud;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Bruger (ROLE_user) må ikke afhænge af OwnerOnly, da Begrænset adgang også har *_OWNER_ONLY.
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('ROLE_update_all','ROLE_user')")
public @interface RequireUpdateAllOrUser {
}
