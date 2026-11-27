import fs from "node:fs";
import path from "node:path";
import type { ChatMessage, ContextUsage } from "../../../../protocol/src/index.ts";
import { readConversationTranscript } from "./transcriptParser.ts";

export interface TranscriptWatcherCallbacks {
  onMessageUpsert: (conversationId: string, message: ChatMessage) => void;
  onContextUsage: (conversationId: string, usage: ContextUsage) => void;
}

interface WatchEntry {
  conversationId: string;
  logsDir: string;
  watcher: fs.FSWatcher | null;
  refCount: number;
  lastSignatures: Map<string, string>;
  lastStepCount: number;
  pollTimer: NodeJS.Timeout;
  debounceTimer: NodeJS.Timeout | null;
}

export class TranscriptWatcher {
  private readonly antigravityDataDir: string;
  private readonly callbacks: TranscriptWatcherCallbacks;
  private watches = new Map<string, WatchEntry>();

  constructor(antigravityDataDir: string, callbacks: TranscriptWatcherCallbacks) {
    this.antigravityDataDir = antigravityDataDir;
    this.callbacks = callbacks;
  }

  watchConversation(conversationId: string): void {
    const existing = this.watches.get(conversationId);
    if (existing) {
      existing.refCount += 1;
      void this.syncNow(conversationId);
      return;
    }

    const logsDir = path.join(
      this.antigravityDataDir,
      "brain",
      conversationId,
      ".system_generated",
      "logs",
    );

    const entry: WatchEntry = {
      conversationId,
      logsDir,
      watcher: null,
      refCount: 1,
      lastSignatures: new Map(),
      lastStepCount: 0,
      pollTimer: setInterval(() => {
        void this.syncNow(conversationId);
      }, 600),
      debounceTimer: null,
    };

    try {
      if (fs.existsSync(logsDir)) {
        entry.watcher = fs.watch(logsDir, () => {
          this.scheduleSync(conversationId);
        });
      }
    } catch {
      // Interval polling continues as fallback.
    }

    this.watches.set(conversationId, entry);
    void this.syncNow(conversationId);
  }

  unwatchConversation(conversationId: string, force = false): void {
    const entry = this.watches.get(conversationId);
    if (!entry) return;
    entry.refCount -= 1;
    if (!force && entry.refCount > 0) return;
    clearInterval(entry.pollTimer);
    if (entry.debounceTimer) clearTimeout(entry.debounceTimer);
    entry.watcher?.close();
    this.watches.delete(conversationId);
  }

  stopAll(): void {
    for (const id of Array.from(this.watches.keys())) {
      this.unwatchConversation(id, true);
    }
  }

  private scheduleSync(conversationId: string): void {
    const entry = this.watches.get(conversationId);
    if (!entry) return;
    if (entry.debounceTimer) clearTimeout(entry.debounceTimer);
    entry.debounceTimer = setTimeout(() => {
      void this.syncNow(conversationId);
    }, 80);
  }

  async syncNow(conversationId: string): Promise<void> {
    const entry = this.watches.get(conversationId);
    if (!entry) return;

    // Attach fs.watch lazily if the directory was just created for a brand-new conversation.
    if (!entry.watcher && fs.existsSync(entry.logsDir)) {
      try {
        entry.watcher = fs.watch(entry.logsDir, () => {
          this.scheduleSync(conversationId);
        });
      } catch {
        // Ignore and keep polling.
      }
    }

    const parsed = await readConversationTranscript(this.antigravityDataDir, conversationId);
    let changed = false;

    for (const msg of parsed.messages) {
      const signature = JSON.stringify({
        status: msg.status,
        blocks: msg.blocks,
        usage: msg.usage,
      });
      if (entry.lastSignatures.get(msg.id) !== signature) {
        entry.lastSignatures.set(msg.id, signature);
        changed = true;
        this.callbacks.onMessageUpsert(conversationId, msg);
      }
    }

    if (changed || parsed.rawStepCount !== entry.lastStepCount) {
      entry.lastStepCount = parsed.rawStepCount;
      this.callbacks.onContextUsage(conversationId, parsed.contextUsage);
    }
  }
}
