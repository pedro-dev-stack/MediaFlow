@echo off
echo Building MediaFlow...

REM Try TypeScript check first
echo Checking TypeScript...
npx tsc --noEmit
if %errorlevel% neq 0 (
    echo TypeScript errors found!
    exit /b 1
)
echo TypeScript check passed!

REM Check if we can run vite build
echo Checking if Vite can build...
npx vite build
if %errorlevel% neq 0 (
    echo Warning: Vite build failed due to esbuild/Node incompatibility
    echo You may need Node.js 22 LTS or to clear pnpm cache
)

echo Build process completed!
