import type { DiaryEntry } from '../types/diary';

const STORAGE_KEY = 'foodplanner_diary_stub';

type DiaryStorage = Record<string, DiaryEntry[]>;

function readStorage(): DiaryStorage {
    try {
        const raw = localStorage.getItem(STORAGE_KEY);
        return raw ? (JSON.parse(raw) as DiaryStorage) : {};
    } catch {
        return {};
    }
}

function writeStorage(data: DiaryStorage): void {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
}

function recalculateMacros(entry: DiaryEntry, quantity: number): DiaryEntry {
    const factor = quantity / entry.baseQuantity;
    return {
        ...entry,
        quantity,
        calories: Math.round(entry.baseCalories * factor),
        protein: Math.round(entry.baseProtein * factor * 10) / 10,
        fat: Math.round(entry.baseFat * factor * 10) / 10,
        carbs: Math.round(entry.baseCarbs * factor * 10) / 10,
    };
}

export async function getDiaryEntries(dateKey: string): Promise<DiaryEntry[]> {
    const storage = readStorage();
    return storage[dateKey] ?? [];
}

export async function addDiaryEntry(
    dateKey: string,
    entry: Omit<DiaryEntry, 'id'>
): Promise<DiaryEntry> {
    const storage = readStorage();
    const created: DiaryEntry = {
        ...entry,
        id: crypto.randomUUID(),
    };
    storage[dateKey] = [...(storage[dateKey] ?? []), created];
    writeStorage(storage);
    return created;
}

export async function updateDiaryEntryQuantity(
    dateKey: string,
    entryId: string,
    quantity: number
): Promise<DiaryEntry[]> {
    const storage = readStorage();
    const list = storage[dateKey] ?? [];
    const updated = list.map((item) =>
        item.id === entryId ? recalculateMacros(item, quantity) : item
    );
    storage[dateKey] = updated;
    writeStorage(storage);
    return updated;
}

export async function deleteDiaryEntry(
    dateKey: string,
    entryId: string
): Promise<DiaryEntry[]> {
    const storage = readStorage();
    const updated = (storage[dateKey] ?? []).filter((item) => item.id !== entryId);
    storage[dateKey] = updated;
    writeStorage(storage);
    return updated;
}