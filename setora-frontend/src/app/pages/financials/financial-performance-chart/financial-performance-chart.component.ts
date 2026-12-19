import {
  ChangeDetectionStrategy,
  Component,
  computed,
  ElementRef,
  HostListener,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { FinancialTrendPoint } from '../../../core/models/financials.model';
import { LanguageService } from '../../../core/services/language.service';

export type SeriesKey = 'revenue' | 'expenses' | 'profit';

interface SeriesConfig {
  key: SeriesKey;
  labelKey: string;
  color: string;
}

interface PlotPoint {
  x: number;
  yRevenue: number;
  yExpenses: number;
  yProfit: number;
  label: string;
  fullLabel: string;
  data: FinancialTrendPoint;
}

interface YTick {
  value: number;
  y: number;
  label: string;
}

const CHART_WIDTH = 760;
const CHART_HEIGHT = 280;
const PAD_TOP = 18;
const PAD_RIGHT = 44;
const PAD_BOTTOM = 38;
const PAD_LEFT = 78;

const SERIES_LIST: readonly SeriesConfig[] = [
  { key: 'revenue', labelKey: 'FINANCIALS.CHART.REVENUE', color: '#52be72' },
  { key: 'expenses', labelKey: 'FINANCIALS.CHART.EXPENSES', color: '#eb824b' },
  { key: 'profit', labelKey: 'FINANCIALS.CHART.PROFIT', color: '#f2ca52' },
];

function computeNiceBounds(values: number[]): { min: number; max: number; step: number } {
  const rawMax = Math.max(...values, 0);
  const rawMin = Math.min(...values, 0);

  if (rawMax === 0 && rawMin === 0) {
    return { min: 0, max: 1000, step: 250 };
  }

  const span = rawMax - rawMin;
  const roughStep = span / 4;
  const magnitude = Math.pow(10, Math.floor(Math.log10(roughStep || 1)));
  const normalized = roughStep / magnitude;

  let niceFactor: number;
  if (normalized <= 1) niceFactor = 1;
  else if (normalized <= 1.5) niceFactor = 1.5;
  else if (normalized <= 2) niceFactor = 2;
  else if (normalized <= 2.5) niceFactor = 2.5;
  else if (normalized <= 5) niceFactor = 5;
  else if (normalized <= 6.5) niceFactor = 6.5;
  else niceFactor = 10;

  const step = niceFactor * magnitude;
  const min = rawMin < 0 ? Math.floor(rawMin / step) * step : 0;
  const max = Math.max(step * 4, Math.ceil(rawMax / step) * step);

  return { min, max, step };
}

@Component({
  selector: 'app-financial-performance-chart',
  standalone: true,
  imports: [TranslocoModule],
  templateUrl: './financial-performance-chart.component.html',
  styleUrl: './financial-performance-chart.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FinancialPerformanceChartComponent {
  private readonly language = inject(LanguageService);
  private readonly chartSvg = viewChild<ElementRef<SVGSVGElement>>('chartSvg');

  readonly points = input.required<FinancialTrendPoint[]>();
  readonly granularity = input<'month' | 'week'>('month');
  readonly isScrollable = computed(() => this.points().length > 6);

  readonly seriesList = SERIES_LIST;
  readonly viewBox = `0 0 ${CHART_WIDTH} ${CHART_HEIGHT}`;
  readonly chartWidth = CHART_WIDTH;
  readonly chartHeight = CHART_HEIGHT;
  readonly padLeft = PAD_LEFT;
  readonly padRight = PAD_RIGHT;
  readonly padTop = PAD_TOP;
  readonly plotBottom = CHART_HEIGHT - PAD_BOTTOM;

  readonly hiddenSeries = signal<ReadonlySet<SeriesKey>>(new Set());
  readonly hoveredIndex = signal<number | null>(null);
  readonly selectedIndex = signal<number | null>(null);
  readonly activeIndex = computed(() => this.hoveredIndex() ?? this.selectedIndex());

  private readonly locale = computed(() =>
    this.language.currentLang() === 'ro' ? 'ro-RO' : 'en-US',
  );

  readonly hasAnyData = computed(() =>
    this.points().some((p) => p.revenue > 0 || p.expenses > 0 || p.profit !== 0),
  );

  readonly chartModel = computed(() => {
    const pts = this.points();
    const hidden = this.hiddenSeries();
    const locale = this.locale();

    const visibleValues: number[] = [];
    for (const p of pts) {
      if (!hidden.has('revenue')) visibleValues.push(p.revenue);
      if (!hidden.has('expenses')) visibleValues.push(p.expenses);
      if (!hidden.has('profit')) visibleValues.push(p.profit);
    }

    const { min, max, step } = computeNiceBounds(visibleValues);
    const plotWidth = CHART_WIDTH - PAD_LEFT - PAD_RIGHT;
    const plotHeight = CHART_HEIGHT - PAD_TOP - PAD_BOTTOM;

    const toY = (value: number): number => {
      if (max === min) return PAD_TOP + plotHeight;
      const ratio = (value - min) / (max - min);
      return PAD_TOP + plotHeight * (1 - ratio);
    };

    const yTicks: YTick[] = [];
    const tickCount = Math.max(1, Math.round((max - min) / step));
    for (let i = 0; i <= tickCount; i++) {
      const value = min + i * step;
      if (value > max + step * 0.01) break;
      yTicks.push({
        value,
        y: toY(value),
        label: this.formatAxisValue(value, locale),
      });
    }

    const shortMonthFmt = new Intl.DateTimeFormat(locale, { month: 'short' });
    const fullMonthFmt = new Intl.DateTimeFormat(locale, { month: 'long', year: 'numeric' });

    const plotPoints: PlotPoint[] = pts.map((data, idx) => {
      const x =
        pts.length === 1
          ? PAD_LEFT + plotWidth / 2
          : PAD_LEFT + (idx / (pts.length - 1)) * plotWidth;

      const dateRef = new Date(data.year, data.monthIndex, 1);
      const shortMonth = this.capitalizeMonth(shortMonthFmt.format(dateRef));
      const fullMonth = this.capitalizeMonth(fullMonthFmt.format(dateRef));

      const label =
        data.granularity === 'week' && data.dayStart !== undefined && data.dayEnd !== undefined
          ? `${data.dayStart}–${data.dayEnd} ${shortMonth}`
          : shortMonth;

      const fullLabel =
        data.granularity === 'week' && data.dayStart !== undefined && data.dayEnd !== undefined
          ? `${data.dayStart}–${data.dayEnd} ${fullMonth}`
          : fullMonth;

      return {
        x,
        yRevenue: toY(data.revenue),
        yExpenses: toY(data.expenses),
        yProfit: toY(data.profit),
        label,
        fullLabel,
        data,
      };
    });

    const hitWidth = pts.length > 1 ? plotWidth / (pts.length - 1) : plotWidth;
    const zeroY = min < 0 && max > 0 ? toY(0) : null;

    return {
      yTicks,
      plotPoints,
      hitWidth,
      zeroY,
      revenuePath: this.buildPath(plotPoints, (p) => p.yRevenue),
      expensesPath: this.buildPath(plotPoints, (p) => p.yExpenses),
      profitPath: this.buildPath(plotPoints, (p) => p.yProfit),
    };
  });

  readonly activePoint = computed<PlotPoint | null>(() => {
    const idx = this.activeIndex();
    const pts = this.chartModel().plotPoints;
    if (idx === null || idx < 0 || idx >= pts.length) return null;
    return pts[idx];
  });

  readonly selectedBand = computed<{ x: number; width: number } | null>(() => {
    const idx = this.selectedIndex();
    const pts = this.chartModel().plotPoints;
    if (idx === null || idx < 0 || idx >= pts.length) return null;
    const selected = pts[idx];

    const hitWidth = this.chartModel().hitWidth;
    const desiredWidth = Math.min(Math.max(hitWidth - 10, 44), 96);
    const minX = PAD_LEFT - 12;
    const maxRight = CHART_WIDTH - PAD_RIGHT + 12;

    const rawX = selected.x - desiredWidth / 2;
    const x = Math.max(minX, Math.min(rawX, maxRight - desiredWidth));
    return { x, width: desiredWidth };
  });

  isSeriesVisible(key: SeriesKey): boolean {
    return !this.hiddenSeries().has(key);
  }

  toggleSeries(key: SeriesKey): void {
    this.hiddenSeries.update((current) => {
      const next = new Set(current);
      if (next.has(key)) {
        next.delete(key);
      } else if (next.size < SERIES_LIST.length - 1) {
        next.add(key);
      }
      return next;
    });
  }

  setHoveredIndex(index: number | null): void {
    this.hoveredIndex.set(index);
    if (index === null || this.selectedIndex() !== index) {
      this.selectedIndex.set(null);
    }
  }

  clearSelection(): void {
    this.hoveredIndex.set(null);
    this.selectedIndex.set(null);
  }

  toggleSelectedIndex(index: number): void {
    this.selectedIndex.update((cur) => (cur === index ? null : index));
  }

  onPointBlur(index: number): void {
    if (this.hoveredIndex() === index) {
      this.hoveredIndex.set(null);
    }
    if (this.selectedIndex() === index) {
      this.selectedIndex.set(null);
    }
  }

  onChartPointerMove(event: PointerEvent): void {
    const idx = this.findNearestPointIndex(event.clientX);
    if (idx !== null) {
      this.setHoveredIndex(idx);
    }
  }

  onChartTouchMove(event: TouchEvent): void {
    const touch = event.touches[0];
    if (!touch) return;
    const idx = this.findNearestPointIndex(touch.clientX);
    if (idx !== null) {
      this.setHoveredIndex(idx);
    }
  }

  private findNearestPointIndex(clientX: number): number | null {
    const svg = this.chartSvg()?.nativeElement;
    const pts = this.chartModel().plotPoints;
    if (!svg || pts.length === 0) return null;

    const rect = svg.getBoundingClientRect();
    if (rect.width <= 0) return null;

    const svgX = ((clientX - rect.left) / rect.width) * CHART_WIDTH;
    let bestIndex = 0;
    let bestDist = Math.abs(pts[0].x - svgX);

    for (let i = 1; i < pts.length; i++) {
      const dist = Math.abs(pts[i].x - svgX);
      if (dist < bestDist) {
        bestDist = dist;
        bestIndex = i;
      }
    }

    return bestIndex;
  }

  @HostListener('document:pointerdown', ['$event'])
  onDocumentPointerDown(event: Event): void {
    if (this.selectedIndex() === null && this.hoveredIndex() === null) {
      return;
    }
    const target = event.target;
    if (!(target instanceof Element) || !target.closest('.chart-svg')) {
      this.clearSelection();
    }
  }

  formatCurrency(value: number): string {
    const formatted = new Intl.NumberFormat(this.locale(), {
      maximumFractionDigits: 0,
    }).format(Math.round(value));
    return `${formatted} RON`;
  }

  private buildPath(points: PlotPoint[], getY: (p: PlotPoint) => number): string {
    if (points.length === 0) return '';
    return points
      .map((p, i) => `${i === 0 ? 'M' : 'L'} ${p.x.toFixed(1)} ${getY(p).toFixed(1)}`)
      .join(' ');
  }

  private formatAxisValue(value: number, locale: string): string {
    const abs = Math.abs(value);
    const sign = value < 0 ? '-' : '';
    if (abs >= 1000) {
      const k = abs / 1000;
      const formatted = new Intl.NumberFormat(locale, {
        maximumFractionDigits: k % 1 === 0 ? 0 : 1,
      }).format(k);
      return `${sign}${formatted}K RON`;
    }
    const formatted = new Intl.NumberFormat(locale, { maximumFractionDigits: 0 }).format(abs);
    return `${sign}${formatted} RON`;
  }

  private capitalizeMonth(raw: string): string {
    const cleaned = raw.replace(/\.$/, '');
    return cleaned.charAt(0).toUpperCase() + cleaned.slice(1);
  }
}
