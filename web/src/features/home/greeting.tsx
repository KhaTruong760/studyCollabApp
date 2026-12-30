// The welcome text at the top of the home page.
export function Greeting({ displayName }: { displayName: string }) {
  return (
    <div className="flex flex-col gap-2">
      <p className="text-sm font-semibold tracking-wide text-[#376E50] uppercase">Your little learning corner</p>
      <h1 className="text-4xl font-semibold text-[#1F3A2E]">Hi, {displayName}!</h1>
      <p className="text-[#6B6B6B]">A little progress is still progress. What are we learning today?</p>
    </div>
  );
}
