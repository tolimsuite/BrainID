import tailwindcss from '@tailwindcss/postcss';
import postcssImport from 'postcss-import';

const tailwindDir = 'node_modules/tailwindcss/';

export default {
  plugins: [postcssImport({ filter: (id) => !id.includes(tailwindDir) }), tailwindcss()]
};
