import { Button } from '@brainid/share-ui';

export function App() {
  return (
    <main className="flex min-h-svh flex-col items-center justify-center gap-4 bg-background p-8 text-foreground">
      <h1 className="text-2xl font-semibold">BrainID Management Console</h1>
      <Button>Sign in</Button>
    </main>
  );
}
