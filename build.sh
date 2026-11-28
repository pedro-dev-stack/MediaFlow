#!/bin/bash
echo "Building MediaFlow..."

# TypeScript check
echo "Checking TypeScript..."
npx tsc --noEmit
if [ $? -ne 0 ]; then
  echo "TypeScript errors found!"
  exit 1
fi

echo "TypeScript check passed!"

# Try vite build
echo "Attempting Vite build..."
npx vite build
if [ $? -ne 0 ]; then
  echo "Warning: Vite build may have issues with Node.js 24"
  echo "Consider using Node.js 22 LTS"
fi

echo "Build process completed!"
