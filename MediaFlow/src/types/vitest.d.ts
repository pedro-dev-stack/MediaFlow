declare module '*.png' {
  const url: string;
  export default url;
}

declare module 'vitest' {
  export function vi(): any;
  export const describe: any;
  export const it: any;
  export const test: any;
  export const expect: any;
  export const beforeAll: any;
  export const afterAll: any;
  export const beforeEach: any;
  export const afterEach: any;
  export function mock<T = any>(path: string, factory: T): any;
}
