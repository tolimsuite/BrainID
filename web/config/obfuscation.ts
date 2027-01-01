import JavaScriptObfuscator from 'javascript-obfuscator';
import type { ObfuscatorOptions } from 'javascript-obfuscator';
import type { Compiler } from 'webpack';

// Obfuscation is friction only; browser anti-debug options stay off and the seed is deterministic.
const OBFUSCATION_OPTIONS: ObfuscatorOptions = {
  compact: true,
  target: 'browser',
  identifierNamesGenerator: 'hexadecimal',
  renameGlobals: false,
  renameProperties: false,
  stringArray: true,
  stringArrayThreshold: 0.75,
  stringArrayEncoding: ['base64'],
  stringArrayRotate: true,
  stringArrayShuffle: true,
  controlFlowFlattening: true,
  controlFlowFlatteningThreshold: 0.25,
  numbersToExpressions: true,
  simplify: true,
  splitStrings: true,
  splitStringsChunkLength: 8,
  deadCodeInjection: false,
  debugProtection: false,
  disableConsoleOutput: false,
  selfDefending: false,
  unicodeEscapeSequence: false,
  sourceMap: false
};

const OBFUSCATION_SEED = 'brainid-web-obfuscation';
const OBFUSCATION_STAGE = 1000;

// Obfuscate only chunks where application-owned bytes are not dominated by vendor bytes.
export const MAX_VENDOR_TO_OWNED_BYTES_RATIO = 4;
const MAX_MODULE_NESTING_DEPTH = 8;

interface ObfuscationWebpack {
  sources: {
    RawSource: new (source: string) => unknown;
  };
}

export interface ObfuscationModuleLike {
  resource?: string;
  rootModule?: ObfuscationModuleLike;
  modules?: Iterable<ObfuscationModuleLike> | ObfuscationModuleLike[];
  size?: () => number;
}

export interface ModuleOwnershipSummary {
  ownedModules: number;
  ownedBytes: number;
  vendorModules: number;
  vendorBytes: number;
  otherModules: number;
  otherBytes: number;
}

export type ModuleOwnership = 'owned' | 'vendor' | 'other';

function isModuleList(
  value: ObfuscationModuleLike['modules']
): value is Iterable<ObfuscationModuleLike> | ObfuscationModuleLike[] {
  return (
    value !== undefined &&
    value !== null &&
    (Array.isArray(value) || typeof (value as Iterable<ObfuscationModuleLike>)[Symbol.iterator] === 'function')
  );
}

function collectLeafModules(
  module: ObfuscationModuleLike,
  depth: number,
  seen: Set<object>
): ObfuscationModuleLike[] {
  if (depth > MAX_MODULE_NESTING_DEPTH || seen.has(module)) {
    return [];
  }
  seen.add(module);
  const nested = module.modules;
  if (isModuleList(nested)) {
    const children = Array.from(nested);
    if (children.length > 0) {
      return children.flatMap((child) => collectLeafModules(child, depth + 1, seen));
    }
  }
  return [module];
}

export function normalizeModuleResource(resource?: string): string | undefined {
  if (!resource) {
    return undefined;
  }
  return resource.replace(/\\/g, '/');
}

export function getModuleResource(module: ObfuscationModuleLike): string | undefined {
  return normalizeModuleResource(module.resource ?? module.rootModule?.resource);
}

export function classifyModuleResource(
  resource: string | undefined,
  appName: string
): ModuleOwnership {
  const normalized = normalizeModuleResource(resource);
  if (!normalized) {
    return 'other';
  }
  if (normalized.includes('/node_modules/')) {
    return 'vendor';
  }
  // Umi's generated .umi runtime is framework glue rather than application source.
  if (normalized.includes('/src/.umi')) {
    return 'other';
  }
  if (
    normalized.includes(`/web/apps/${appName}/src/`) ||
    normalized.includes('/web/packages/')
  ) {
    return 'owned';
  }
  return 'other';
}

export function isApplicationOwnedModule(
  module: ObfuscationModuleLike,
  appName: string
): boolean {
  return collectLeafModules(module, 0, new Set()).some(
    (leaf) => classifyModuleResource(getModuleResource(leaf), appName) === 'owned'
  );
}

export function applicationOwnedModuleTest(
  appName: string
): (module: ObfuscationModuleLike) => boolean {
  return (module) => isApplicationOwnedModule(module, appName);
}

function moduleByteSize(module: ObfuscationModuleLike): number {
  if (typeof module.size !== 'function') {
    return 0;
  }
  const size = Number(module.size());
  return Number.isFinite(size) && size > 0 ? size : 0;
}

export function summarizeModuleOwnership(
  modules: Iterable<ObfuscationModuleLike>,
  appName: string
): ModuleOwnershipSummary {
  const summary: ModuleOwnershipSummary = {
    ownedModules: 0,
    ownedBytes: 0,
    vendorModules: 0,
    vendorBytes: 0,
    otherModules: 0,
    otherBytes: 0
  };
  for (const module of modules) {
    for (const leaf of collectLeafModules(module, 0, new Set())) {
      const kind = classifyModuleResource(getModuleResource(leaf), appName);
      const bytes = moduleByteSize(leaf);
      if (kind === 'owned') {
        summary.ownedModules += 1;
        summary.ownedBytes += bytes;
      } else if (kind === 'vendor') {
        summary.vendorModules += 1;
        summary.vendorBytes += bytes;
      } else {
        summary.otherModules += 1;
        summary.otherBytes += bytes;
      }
    }
  }
  return summary;
}

export function shouldObfuscateChunk(summary: ModuleOwnershipSummary): boolean {
  if (summary.ownedModules === 0 || summary.ownedBytes === 0) {
    return false;
  }
  if (summary.vendorModules === 0 || summary.vendorBytes === 0) {
    return true;
  }
  return summary.vendorBytes <= summary.ownedBytes * MAX_VENDOR_TO_OWNED_BYTES_RATIO;
}

interface CompilationAsset {
  name: string;
  source: { source: () => string | Buffer };
}

interface SourceMapAwareCompilation {
  getAssets: () => CompilationAsset[];
  deleteAsset: (name: string) => boolean;
}

export function removeSourceMapAssets(compilation: SourceMapAwareCompilation): string[] {
  const dropped: string[] = [];
  for (const asset of compilation.getAssets()) {
    if (asset.name.endsWith('.map')) {
      compilation.deleteAsset(asset.name);
      dropped.push(asset.name);
    }
  }
  return dropped;
}

interface ChunkLike {
  name?: string | null;
  files: Iterable<string>;
}

interface CompilationLike {
  chunks: Iterable<ChunkLike>;
  chunkGraph: {
    getChunkModulesIterable: (chunk: ChunkLike) => Iterable<ObfuscationModuleLike>;
  };
  getAsset: (name: string) => CompilationAsset | undefined;
  updateAsset: (name: string, source: unknown) => void;
  getAssets: () => CompilationAsset[];
  deleteAsset: (name: string) => boolean;
}

export class BrainIdObfuscatorPlugin {
  private readonly webpack: ObfuscationWebpack;
  private readonly appName: string;

  constructor(webpack: ObfuscationWebpack, appName: string) {
    this.webpack = webpack;
    this.appName = appName;
  }

  apply(compiler: Compiler): void {
    compiler.hooks.thisCompilation.tap('BrainIdObfuscatorPlugin', (compilation) => {
      compilation.hooks.processAssets.tap(
        { name: 'BrainIdObfuscatorPlugin', stage: OBFUSCATION_STAGE },
        () => {
          const typed = compilation as unknown as CompilationLike;
          const droppedMaps = removeSourceMapAssets(typed);
          if (droppedMaps.length > 0) {
            // Source maps would expose unobfuscated source, so any emitted map fails the build.
            throw new Error(
              `BrainID obfuscation aborted: unexpected source maps emitted: ${droppedMaps.join(', ')}`
            );
          }
          this.obfuscateOwnedChunks(typed);
        }
      );
    });
  }

  private obfuscateOwnedChunks(compilation: CompilationLike): void {
    for (const chunk of compilation.chunks) {
      const jsFiles = Array.from(chunk.files).filter((file) => file.endsWith('.js'));
      if (jsFiles.length === 0) {
        continue;
      }
      const modules = compilation.chunkGraph.getChunkModulesIterable(chunk);
      const summary = summarizeModuleOwnership(modules, this.appName);
      if (process.env.BRAINID_OBFUSCATION_DEBUG === 'true') {
        console.error(
          `[brainid-obfuscation] chunk=${String(chunk.name)} files=${jsFiles.join(',')} summary=${JSON.stringify(summary)}`
        );
      }
      if (!shouldObfuscateChunk(summary)) {
        continue;
      }

      for (const file of jsFiles) {
        const asset = compilation.getAsset(file);
        if (!asset) {
          continue;
        }
        const source = asset.source.source();
        const sourceText = typeof source === 'string' ? source : source.toString('utf8');
        if (!sourceText) {
          continue;
        }
        const obfuscated = JavaScriptObfuscator.obfuscate(sourceText, {
          ...OBFUSCATION_OPTIONS,
          seed: `${OBFUSCATION_SEED}:${file}`
        }).getObfuscatedCode();
        const obfuscatedSource = new this.webpack.sources.RawSource(obfuscated);
        compilation.updateAsset(
          file,
          obfuscatedSource as Parameters<typeof compilation.updateAsset>[1]
        );
      }
    }
  }
}
