import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';

/** Section of the page listed in the menu. */
export interface SectionNavItem {
    /** Id of the page element the link scrolls to. */
    id: string;
    /** Text of the link. */
    label: string;
}

/** Properties of the section menu. */
interface SectionNavProps {
    /** Sections of the page in display order. */
    sections: SectionNavItem[];
    /** Heading above the links; defaults to "On this page". */
    title?: string;
    /** Additional CSS classes of the menu. */
    className?: string;
}

/** Distance from the top of the window in pixels; a section becomes current once its top passes this line. */
const ACTIVE_LINE_PX = 120;

/**
 * Finds the section the user is currently reading: the last one whose top is above the active line. At the very
 * bottom of the page the last section is chosen, even if it is too short to reach the line.
 *
 * @param ids - the ids of the sections in page order
 * @returns the id of the current section, or null when none is on the page
 */
function findActiveSection(ids: string[]): string | null {
    const elements = ids
        .map((id) => document.getElementById(id))
        .filter((el): el is HTMLElement => el !== null);
    if (elements.length === 0) return null;

    const scrolledToBottom =
        window.innerHeight + window.scrollY >= document.documentElement.scrollHeight - 2;
    if (scrolledToBottom) return elements[elements.length - 1].id;

    let active = elements[0].id;
    for (const el of elements) {
        if (el.getBoundingClientRect().top <= ACTIVE_LINE_PX) active = el.id;
    }
    return active;
}

/**
 * Side menu for long pages with several sections. Each link scrolls smoothly to its section, and the section
 * that is being read is highlighted. The menu is hidden on small screens, where there is no room for a side
 * column.
 *
 * @remarks
 * Every listed section needs an element with the same id on the page.
 */
export default function SectionNav({ sections, title, className = '' }: SectionNavProps) {
    const { t } = useTranslation();
    /** Id of the section that is being read. */
    const [activeId, setActiveId] = useState<string | null>(null);

    /** Ids of the sections joined into one text, so the effect runs only when they really change. */
    const idsKey = sections.map((s) => s.id).join('|');

    /** Updates the current section on scrolling and resizing, at most once per frame. */
    useEffect(() => {
        const ids = idsKey ? idsKey.split('|') : [];
        let frame = 0;

        const update = () => {
            frame = 0;
            setActiveId(findActiveSection(ids));
        };
        const scheduleUpdate = () => {
            if (frame === 0) frame = window.requestAnimationFrame(update);
        };

        scheduleUpdate();
        window.addEventListener('scroll', scheduleUpdate, { passive: true });
        window.addEventListener('resize', scheduleUpdate);
        return () => {
            window.removeEventListener('scroll', scheduleUpdate);
            window.removeEventListener('resize', scheduleUpdate);
            if (frame !== 0) window.cancelAnimationFrame(frame);
        };
    }, [idsKey]);

    /** Scrolls to a section, without animation when the user prefers reduced motion. */
    const scrollTo = (id: string) => {
        const el = document.getElementById(id);
        if (!el) return;
        const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        el.scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth', block: 'start' });
        setActiveId(id);
    };

    if (sections.length === 0) return null;

    return (
        <nav
            aria-label={title ?? t('sectionNav.title')}
            className={`hidden lg:block sticky top-6 self-start ${className}`}
        >
            <p className="text-xs font-bold text-gray-500 uppercase tracking-wide px-3 mb-2">
                {title ?? t('sectionNav.title')}
            </p>
            <ul className="flex flex-col gap-0.5 border-l-2 border-gray-200">
                {sections.map((section) => {
                    const active = section.id === activeId;
                    return (
                        <li key={section.id}>
                            <a
                                href={`#${section.id}`}
                                onClick={(e) => {
                                    e.preventDefault();
                                    scrollTo(section.id);
                                }}
                                aria-current={active ? 'location' : undefined}
                                className={`block -ml-0.5 border-l-2 pl-3 pr-2 py-1.5 text-sm transition ${
                                    active
                                        ? 'border-emerald-600 text-emerald-700 font-semibold'
                                        : 'border-transparent text-gray-600 hover:text-gray-900 hover:border-gray-400'
                                }`}
                            >
                                {section.label}
                            </a>
                        </li>
                    );
                })}
            </ul>
        </nav>
    );
}
