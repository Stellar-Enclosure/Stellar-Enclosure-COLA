import tsPlugin from '@typescript-eslint/eslint-plugin'
import tsParser from '@typescript-eslint/parser'
import reactHooks from 'eslint-plugin-react-hooks'

export default [
  {ignores: ['dist/**', 'coverage/**', '.generated/**', 'src/generated/**', 'public/**']},
  {rules: {'no-empty': 'error'}},
  {
    files: ['**/*.{ts,tsx}'],
    languageOptions: {parser: tsParser},
    plugins: {'@typescript-eslint': tsPlugin, 'react-hooks': reactHooks},
    rules: {
      '@typescript-eslint/ban-ts-comment': 'error',
      '@typescript-eslint/no-explicit-any': 'error',
      'react-hooks/rules-of-hooks': 'error',
      'react-hooks/exhaustive-deps': 'error',
    },
  },
]
