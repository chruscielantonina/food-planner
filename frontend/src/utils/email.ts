/** Pattern of a complete email address. */
const EMAIL_REGEX = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

/** Pattern of the part after `@`: labels separated by dots, with at least two letters after the last dot. */
const DOMAIN_REGEX = /^[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$/;

/** Problem found in an email address: no `@` sign, an incomplete domain, or another error. */
export type EmailProblem = 'missingAt' | 'missingDomain' | 'invalid';

/**
 * Checks an email address before the login or registration request is sent.
 *
 * @param value - the address typed by the user
 * @returns the problem, or null when the address looks correct
 */
export function getEmailProblem(value: string): EmailProblem | null {
    const email = value.trim();
    const atIndex = email.lastIndexOf('@');

    if (atIndex === -1) {
        return 'missingAt';
    }

    const domain = email.slice(atIndex + 1);
    if (!DOMAIN_REGEX.test(domain)) {
        return 'missingDomain';
    }

    return EMAIL_REGEX.test(email) ? null : 'invalid';
}

/**
 * Finds the translation key of the message that describes a problem.
 *
 * @param problem - the problem found in the address
 * @returns the translation key
 */
export function emailProblemKey(problem: EmailProblem): string {
    return `emailValidation.${problem}`;
}