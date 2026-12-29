import JavaScriptObfuscator from 'javascript-obfuscator';
import type { ObfuscatorOptions } from 'javascript-obfuscator';
import type { Compiler } from 'webpack';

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
  unicodeEscapeSequence: false
};

const OBFUSCATION_SEED = 'brainid-web-obfuscation';
const OBFUSCATION_STAGE = 1000;

interface ObfuscationWebpack {
  sources: {
    RawSource: new (source: string) => unknown;
  };
}

interface ChunkModule {
  resource?: string;
  rootModule?: ChunkModule;
}

function getChunkModuleResource(module: ChunkModule): string | undefined {
  return module.resource ?? module.rootModule?.resource;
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
          const appMarker = `/web/apps/${this.appName}/src/`;
          const packagesMarker = '/web/packages/';

          for (const chunk of compilation.chunks) {
            if (chunk.name === 'umi') {
              continue;
            }
            const jsFiles = Array.from(chunk.files).filter((file) => file.endsWith('.js'));
            if (jsFiles.length === 0) {
              continue;
            }

            let ownedModules = 0;
            let vendorModules = 0;
            const modules = compilation.chunkGraph.getChunkModulesIterable(
              chunk
            ) as Iterable<ChunkModule>;
            for (const module of modules) {
              const resource = getChunkModuleResource(module);
              if (!resource) {
                continue;
              }
              const normalized = resource.replace(/\\/g, '/');
              if (normalized.includes(appMarker) || normalized.includes(packagesMarker)) {
                ownedModules += 1;
              } else if (normalized.includes('/node_modules/')) {
                vendorModules += 1;
              }
            }

            if (ownedModules === 0 || vendorModules > 50) {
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
      );
    });
  }
}
