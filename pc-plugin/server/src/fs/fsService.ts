import fs from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import type {
  FsBreadcrumb,
  FsEntry,
  FsListResponse,
  FsRootEntry,
  WorkspaceSummary,
} from "../../../../protocol/src/index.ts";

const WINDOWS_INVALID_NAME = /[<>:"/\\|?*\x00-\x1F]/;

export class FsValidationError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "FsValidationError";
  }
}

export class FsService {
  async getRoots(workspaces: WorkspaceSummary[]): Promise<FsRootEntry[]> {
    const roots: FsRootEntry[] = [];
    const seen = new Set<string>();

    const home = os.homedir();
    if (home) {
      const resolved = path.resolve(home);
      seen.add(resolved.toLowerCase());
      roots.push({ name: "Home", path: resolved, kind: "home" });
    }

    if (process.platform === "win32") {
      for (let code = 67; code <= 90; code++) {
        const drive = `${String.fromCharCode(code)}:\\`;
        try {
          await fs.access(drive);
          if (!seen.has(drive.toLowerCase())) {
            seen.add(drive.toLowerCase());
            roots.push({
              name: `Local Disk (${drive.slice(0, 2)})`,
              path: drive,
              kind: "drive",
            });
          }
        } catch {
          // Drive does not exist or is inaccessible.
        }
      }
    } else if (!seen.has("/")) {
      roots.push({ name: "Root (/)", path: "/", kind: "drive" });
    }

    for (const ws of workspaces) {
      const resolved = path.resolve(ws.rootPath);
      if (!seen.has(resolved.toLowerCase())) {
        seen.add(resolved.toLowerCase());
        roots.push({
          name: ws.name || path.basename(resolved),
          path: resolved,
          kind: "workspace",
        });
      }
    }

    return roots;
  }

  async listDirectory(targetPath: string, includeHidden = false): Promise<FsListResponse> {
    const resolved = path.resolve(targetPath || os.homedir());
    const stat = await fs.stat(resolved);
    if (!stat.isDirectory()) {
      throw new Error(`Path is not a directory: ${resolved}`);
    }

    const dirents = await fs.readdir(resolved, { withFileTypes: true });
    const entries: FsEntry[] = [];

    for (const dirent of dirents) {
      const isHidden = dirent.name.startsWith(".");
      if (!includeHidden && isHidden) continue;

      const fullPath = path.join(resolved, dirent.name);
      const isDirectory = dirent.isDirectory();

      let sizeBytes: number | undefined;
      let modifiedAt: string | undefined;
      try {
        const entryStat = await fs.stat(fullPath);
        sizeBytes = isDirectory ? undefined : entryStat.size;
        modifiedAt = entryStat.mtime.toISOString();
      } catch {
        // Ignore unreadable metadata (e.g. Windows system junctions).
      }

      entries.push({
        name: dirent.name,
        path: fullPath,
        isDirectory,
        isHidden,
        sizeBytes,
        modifiedAt,
      });
    }

    entries.sort((a, b) => {
      if (a.isDirectory !== b.isDirectory) {
        return a.isDirectory ? -1 : 1;
      }
      return a.name.localeCompare(b.name, undefined, { sensitivity: "base" });
    });

    const parsed = path.parse(resolved);
    const parentPath =
      resolved.toLowerCase() === parsed.root.toLowerCase()
        ? null
        : path.dirname(resolved);

    return {
      currentPath: resolved,
      parentPath,
      breadcrumbs: this.buildBreadcrumbs(resolved),
      entries,
    };
  }

  async mkdir(parentPath: string, name: string): Promise<FsEntry> {
    const trimmedName = name.trim();
    if (!trimmedName || trimmedName === "." || trimmedName === "..") {
      throw new FsValidationError("Invalid folder name");
    }
    if (
      trimmedName.includes("/") ||
      trimmedName.includes("\\") ||
      WINDOWS_INVALID_NAME.test(trimmedName)
    ) {
      throw new FsValidationError("Folder name contains invalid characters");
    }

    const resolvedParent = path.resolve(parentPath);
    const parentStat = await fs.stat(resolvedParent);
    if (!parentStat.isDirectory()) {
      throw new FsValidationError("Parent path is not a directory");
    }

    const target = path.resolve(resolvedParent, trimmedName);
    const relative = path.relative(resolvedParent, target);
    if (relative.startsWith("..") || path.isAbsolute(relative)) {
      throw new FsValidationError("Path traversal is not allowed");
    }

    await fs.mkdir(target, { recursive: false });
    const stat = await fs.stat(target);

    return {
      name: trimmedName,
      path: target,
      isDirectory: true,
      isHidden: trimmedName.startsWith("."),
      modifiedAt: stat.mtime.toISOString(),
    };
  }

  private buildBreadcrumbs(resolvedPath: string): FsBreadcrumb[] {
    const parsed = path.parse(resolvedPath);
    const root = parsed.root;
    const rest = resolvedPath.slice(root.length);
    const parts = rest.split(path.sep).filter(Boolean);

    const breadcrumbs: FsBreadcrumb[] = [
      {
        label: root.replace(/\\$/, "") || "/",
        path: root,
      },
    ];

    let cursor = root;
    for (const part of parts) {
      cursor = path.join(cursor, part);
      breadcrumbs.push({
        label: part,
        path: cursor,
      });
    }

    return breadcrumbs;
  }
}
