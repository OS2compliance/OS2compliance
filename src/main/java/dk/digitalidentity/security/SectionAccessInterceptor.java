package dk.digitalidentity.security;

import dk.digitalidentity.security.annotations.sections.RequireNoSection;
import dk.digitalidentity.security.annotations.sections.RequireSection;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.core.annotation.MergedAnnotations.SearchStrategy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class SectionAccessInterceptor implements HandlerInterceptor {

	private final ConcurrentMap<HandlerMethod, List<String>> cache = new ConcurrentHashMap<>();

	@Override
	public boolean preHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler) {
		if (!(handler instanceof HandlerMethod handlerMethod)) {
			return true;
		}

		final List<String> requiredSections = cache.computeIfAbsent(handlerMethod, SectionAccessInterceptor::resolveRequiredSections);
		if (requiredSections.isEmpty()) {
			return true;
		}

		if (SecurityContextHolder.getContext().getAuthentication() == null
				|| requiredSections.stream().noneMatch(SecurityUtil::isOperationAllowed)) {
			throw new AccessDeniedException("Ingen adgang til modulet");
		}
		return true;
	}

	static List<String> resolveRequiredSections(final HandlerMethod handlerMethod) {
		return resolveRequiredSections(handlerMethod.getMethod(), handlerMethod.getBeanType());
	}

	public static List<String> resolveRequiredSections(final Method method, final Class<?> beanType) {
		if (isExempt(method, beanType)) {
			return List.of();
		}
		final List<String> onMethod = sectionsOn(method);
		if (!onMethod.isEmpty()) {
			return onMethod;
		}
		return sectionsOn(beanType);
	}

	public static boolean isExempt(final Method method, final Class<?> beanType) {
		if (!sectionsOn(method).isEmpty()) {
			return false;
		}
		return AnnotatedElementUtils.hasAnnotation(method, RequireNoSection.class) || AnnotatedElementUtils.hasAnnotation(beanType, RequireNoSection.class);
	}

	private static List<String> sectionsOn(final AnnotatedElement element) {
		return MergedAnnotations.from(element, SearchStrategy.TYPE_HIERARCHY)
				.stream(RequireSection.class)
				.map(MergedAnnotation::synthesize)
				.map(RequireSection::value)
				.distinct()
				.toList();
	}
}
