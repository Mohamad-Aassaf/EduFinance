import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import remarkBreaks from "remark-breaks";

const PLUGINS = [remarkGfm, remarkBreaks];

const COMPONENTS = {
  a: ({ node: _node, ...props }) => <a {...props} target="_blank" rel="noopener noreferrer" />,
  table: ({ node: _node, ...props }) => (
    <div className="bot-table">
      <table {...props} />
    </div>
  ),
  // O FinBot não deve usar títulos; se usar, ficam no tamanho do texto
  h1: ({ node: _node, ...props }) => <p className="bot-heading" {...props} />,
  h2: ({ node: _node, ...props }) => <p className="bot-heading" {...props} />,
  h3: ({ node: _node, ...props }) => <p className="bot-heading" {...props} />,
};

/** Liga as citações [1], [2]... às fontes da web e corrige marcadores que o markdown não reconhece. */
function prepararTexto(content, sources) {
  let texto = (content || "").replace(/^(\s*)• /gm, "$1- ");
  if (sources?.length) {
    texto = texto.replace(/\[(\d{1,2})\](?![(\]])/g, (marca, n) => {
      const url = sources[Number(n) - 1]?.url;
      return url ? `[\\[${n}\\]](${url})` : marca;
    });
  }
  return texto;
}

export default function Markdown({ content, sources, className = "" }) {
  return (
    <div className={`bot-message ${className}`}>
      <ReactMarkdown remarkPlugins={PLUGINS} components={COMPONENTS}>
        {prepararTexto(content, sources)}
      </ReactMarkdown>
    </div>
  );
}
