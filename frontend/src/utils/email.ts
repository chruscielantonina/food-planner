// Client-side check of an e-mail address, run before a login or sign-up request is sent.
// Returns the i18n key (emailValidation.*) that describes the problem, or null when the address looks valid.

const EMAIL_REGEX = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

// Domain part: labels separated by dots, ending with a top-level domain of at least two letters
const DOMAIN_REGEX = /^[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$/;

export type EmailProblem = 'missingAt' | 'missingDomain' | 'invalid';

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

export function emailProblemKey(problem: EmailProblem): string {
    return `emailValidation.${problem}`;
}