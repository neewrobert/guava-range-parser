package io.github.neewrobert.guavarangeparser.jackson3;

import tools.jackson.core.JacksonException;

/** Keeps the original parse failure reachable from the exception Jackson raises for it. */
final class FailureCauses {

  private FailureCauses() {}

  /**
   * Sets {@code cause} as the cause of {@code failure}. An exception that already has a cause, or
   * that was created with an explicit {@code null} one, cannot take a new cause; {@code cause} is
   * then added as a suppressed exception instead.
   *
   * @param failure the exception raised by Jackson
   * @param cause the failure that led to it
   * @return {@code failure}
   */
  static JacksonException attach(JacksonException failure, Throwable cause) {
    try {
      return failure.withCause(cause);
    } catch (IllegalStateException causeAlreadySet) {
      failure.addSuppressed(cause);
      return failure;
    }
  }
}
