package dk.digitalidentity.model.dto;

import dk.digitalidentity.service.AssetFieldOwnershipService.Client;

/** A system maintaining asset fields through its API key; iconPath is null without an icon. */
public record SourceSystemDTO(String name, String iconPath) {
	public static SourceSystemDTO of(final Client client) {
		return new SourceSystemDTO(client.name(), client.iconPath());
	}
}
