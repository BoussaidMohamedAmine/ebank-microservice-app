import { Pipe, PipeTransform } from '@angular/core';

/**
 * Mini rendu Markdown pour les réponses du chatbot (gras, italique, code, listes).
 * Le texte est échappé AVANT la transformation, et Angular assainit ensuite le HTML
 * injecté via [innerHTML] : aucun HTML venant du modèle n'est exécuté.
 */
@Pipe({ name: 'markdown' })
export class MarkdownPipe implements PipeTransform {
  transform(text: string | null | undefined): string {
    if (!text) return '';
    const out: string[] = [];
    for (const raw of escapeHtml(text).split(/\r?\n/)) {
      const line = raw.trimEnd();
      if (!line.trim()) {
        out.push('<div class="md-gap"></div>');
        continue;
      }
      const sub = /^\s{2,}/.test(line) ? ' md-sub' : '';
      let m: RegExpMatchArray | null;
      if ((m = line.match(/^\s*(\d+)[.)]\s+(.*)$/))) {
        out.push(`<div class="md-li${sub}"><span class="md-num">${m[1]}.</span><span>${inline(m[2])}</span></div>`);
      } else if ((m = line.match(/^\s*[-*•]\s+(.*)$/))) {
        out.push(`<div class="md-li${sub}"><span class="md-dot"></span><span>${inline(m[1])}</span></div>`);
      } else if ((m = line.match(/^\s*#{1,6}\s+(.*)$/))) {
        out.push(`<p><strong>${inline(m[1])}</strong></p>`);
      } else {
        out.push(`<p>${inline(line.trim())}</p>`);
      }
    }
    // Supprime les espacements en début et fin de message
    while (out[0] === '<div class="md-gap"></div>') out.shift();
    while (out.at(-1) === '<div class="md-gap"></div>') out.pop();
    return out.join('');
  }
}

function escapeHtml(s: string): string {
  return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

function inline(s: string): string {
  return s
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/(^|[^*])\*([^*\s][^*]*)\*/g, '$1<em>$2</em>');
}
