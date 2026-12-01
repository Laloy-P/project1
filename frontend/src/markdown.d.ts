/** Markdown files imported as text, inlined at build time (`loader` option in angular.json). */
declare module '*.md' {
  const content: string;
  export default content;
}
