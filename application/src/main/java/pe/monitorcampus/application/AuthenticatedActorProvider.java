package pe.monitorcampus.application;

import java.util.OptionalLong;

/**
 * Trusted server identity boundary. No production authentication source is registered yet.
 * An adapter must receive verified identity mapped to an existing academic user.
 * Request parameters, headers containing an arbitrary ID, and CAMPUS_APP are not identities.
 */
@FunctionalInterface
public interface AuthenticatedActorProvider {
    OptionalLong authenticatedUserId();
}
