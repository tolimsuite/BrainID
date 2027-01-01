import { describe, expect, it } from 'vitest';

import {
  MAX_VENDOR_TO_OWNED_BYTES_RATIO,
  classifyModuleResource,
  isApplicationOwnedModule,
  removeSourceMapAssets,
  shouldObfuscateChunk,
  summarizeModuleOwnership
} from './obfuscation';
import type { ModuleOwnershipSummary, ObfuscationModuleLike } from './obfuscation';

function moduleWith(
  resource: string,
  bytes: number,
  modules?: ObfuscationModuleLike[]
): ObfuscationModuleLike {
  return {
    resource,
    modules,
    size: () => bytes
  };
}

function concatenated(
  resource: string,
  bytes: number,
  modules: ObfuscationModuleLike[]
): ObfuscationModuleLike {
  return {
    resource,
    modules,
    size: () => bytes
  };
}

const OWNED_RESOURCE = '/repo/web/apps/auth/src/app.tsx';
const PACKAGE_RESOURCE = '/repo/web/packages/site-ui/src/theme/theme.ts';
const VENDOR_RESOURCE = '/repo/web/node_modules/react/index.js';
const GENERATED_RESOURCE = '/repo/web/apps/auth/src/.umi-production/core/umi.ts';

describe('classifyModuleResource', () => {
  it('classifies application source and shared workspace packages as owned', () => {
    expect(classifyModuleResource(OWNED_RESOURCE, 'auth')).toBe('owned');
    expect(classifyModuleResource(PACKAGE_RESOURCE, 'auth')).toBe('owned');
    expect(classifyModuleResource(OWNED_RESOURCE, 'uc')).toBe('other');
  });

  it('classifies dependencies as vendor and generated Umi files as other', () => {
    expect(classifyModuleResource(VENDOR_RESOURCE, 'auth')).toBe('vendor');
    expect(classifyModuleResource(GENERATED_RESOURCE, 'auth')).toBe('other');
    expect(classifyModuleResource(undefined, 'auth')).toBe('other');
  });

  it('normalizes Windows separators before matching', () => {
    expect(
      classifyModuleResource('/repo/web/apps/auth/src/app.tsx'.replace(/\//g, '\\'), 'auth')
    ).toBe('owned');
  });
});

describe('summarizeModuleOwnership', () => {
  it('traverses ConcatenatedModule inner modules for ownership and size', () => {
    const summary = summarizeModuleOwnership(
      [
        moduleWith(OWNED_RESOURCE, 120),
        concatenated('/repo/web/packages/site-ui/src/index.ts', 500, [
          moduleWith(PACKAGE_RESOURCE, 300),
          moduleWith(VENDOR_RESOURCE, 200)
        ]),
        moduleWith(GENERATED_RESOURCE, 50)
      ],
      'auth'
    );
    expect(summary).toEqual({
      ownedModules: 2,
      ownedBytes: 420,
      vendorModules: 1,
      vendorBytes: 200,
      otherModules: 1,
      otherBytes: 50
    });
  });

  it('treats the application shell as owned when modules are concatenated', () => {
    const shell = concatenated('/repo/web/apps/auth/src/app.tsx', 40, [
      moduleWith(OWNED_RESOURCE, 40)
    ]);
    expect(isApplicationOwnedModule(shell, 'auth')).toBe(true);
    expect(isApplicationOwnedModule(moduleWith(VENDOR_RESOURCE, 999), 'auth')).toBe(false);
  });
});

describe('shouldObfuscateChunk', () => {
  const summary = (partial: Partial<ModuleOwnershipSummary>): ModuleOwnershipSummary => ({
    ownedModules: 0,
    ownedBytes: 0,
    vendorModules: 0,
    vendorBytes: 0,
    otherModules: 0,
    otherBytes: 0,
    ...partial
  });

  it('obfuscates chunks that contain application-owned code without vendor modules', () => {
    expect(shouldObfuscateChunk(summary({ ownedModules: 3, ownedBytes: 300 }))).toBe(true);
  });

  it('obfuscates mildly mixed chunks', () => {
    expect(
      shouldObfuscateChunk(
        summary({ ownedModules: 5, ownedBytes: 1_000, vendorModules: 2, vendorBytes: 2_000 })
      )
    ).toBe(true);
  });

  it('skips vendor-only chunks', () => {
    expect(shouldObfuscateChunk(summary({ vendorModules: 900, vendorBytes: 2_000_000 }))).toBe(
      false
    );
  });

  it('skips chunks where vendor bytes dominate the owned bytes', () => {
    const vendorBytes = 1_000 * MAX_VENDOR_TO_OWNED_BYTES_RATIO + 1;
    expect(
      shouldObfuscateChunk(
        summary({ ownedModules: 1, ownedBytes: 1_000, vendorModules: 4, vendorBytes })
      )
    ).toBe(false);
    expect(
      shouldObfuscateChunk(
        summary({
          ownedModules: 1,
          ownedBytes: 1_000,
          vendorModules: 4,
          vendorBytes: 1_000 * MAX_VENDOR_TO_OWNED_BYTES_RATIO
        })
      )
    ).toBe(true);
  });

  it('skips modules whose sizes are unknown', () => {
    expect(shouldObfuscateChunk(summary({ ownedModules: 2 }))).toBe(false);
  });
});

describe('removeSourceMapAssets', () => {
  it('drops every emitted .map asset and reports its name', () => {
    const names = ['umi.js', 'umi.js.map', 'chunk.js', 'chunk.js.map'];
    const deleted: string[] = [];
    const compilation = {
      getAssets: () =>
        names.map((name) => ({
          name,
          source: { source: () => (name.endsWith('.map') ? '{}' : 'code') }
        })),
      deleteAsset: (name: string) => {
        const index = names.indexOf(name);
        if (index === -1) {
          return false;
        }
        names.splice(index, 1);
        deleted.push(name);
        return true;
      }
    };
    expect(removeSourceMapAssets(compilation)).toEqual(['umi.js.map', 'chunk.js.map']);
    expect(deleted).toEqual(['umi.js.map', 'chunk.js.map']);
    expect(names).toEqual(['umi.js', 'chunk.js']);
  });

  it('leaves ordinary assets untouched when there are no source maps', () => {
    const compilation = {
      getAssets: () => [{ name: 'umi.js', source: { source: () => 'code' } }],
      deleteAsset: () => {
        throw new Error('must not delete non-map assets');
      }
    };
    expect(removeSourceMapAssets(compilation)).toEqual([]);
  });
});
