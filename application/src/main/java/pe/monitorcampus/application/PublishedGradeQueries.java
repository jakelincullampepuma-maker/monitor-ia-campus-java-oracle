package pe.monitorcampus.application;

/**
 * Required boundary for future HTTP grade reads, not a production implementation or approval flag.
 * An implementation must apply the team/DBA-approved publication predicate inside its bounded SQL,
 * together with the live scope checks required by GradeQueries. Never filter a page after fetching.
 * No implementation is registered until the real projection and state semantics are approved.
 */
@FunctionalInterface
public interface PublishedGradeQueries extends GradeQueries { }
