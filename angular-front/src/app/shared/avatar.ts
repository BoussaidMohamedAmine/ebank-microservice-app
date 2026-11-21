import { Component, computed, input } from '@angular/core';

/** Avatar rond avec initiales et dégradé dont la couleur est dérivée du nom. */
@Component({
  selector: 'app-avatar',
  template: `<span
    class="avatar"
    [style.width.px]="size()"
    [style.height.px]="size()"
    [style.font-size.px]="size() * 0.38"
    [style.background]="background()"
    [attr.aria-label]="name()"
    >{{ initials() }}</span
  >`,
  styles: `
    :host { display: inline-flex; flex: none; }
    .avatar {
      display: inline-grid;
      place-items: center;
      border-radius: 50%;
      color: #fff;
      font-weight: 600;
      letter-spacing: 0.02em;
      user-select: none;
    }
  `,
})
export class Avatar {
  name = input<string | undefined>('');
  size = input(36);

  initials = computed(() => {
    const parts = (this.name() || '?').trim().split(/\s+/);
    return ((parts[0]?.[0] ?? '') + (parts[1]?.[0] ?? '')).toUpperCase() || '?';
  });

  background = computed(() => {
    const name = this.name() || '';
    let hash = 0;
    for (const ch of name) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
    // Teintes autour du violet, du rose et du bleu pour rester dans le thème
    const hues = [255, 270, 285, 300, 320, 230, 210];
    const h = hues[hash % hues.length];
    return `linear-gradient(135deg, hsl(${h} 85% 72%), hsl(${h + 25} 70% 55%))`;
  });
}
