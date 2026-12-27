import {
  Activity, Bell, Bot, Brain, Building2, CalendarDays, ChartColumn, ChartNoAxesCombined, CircleAlert,
  CircleCheck, CircleX, ClipboardList, Clock, Dna, FileText, FlaskConical, FolderOpen, Globe, Hospital,
  Inbox, Info, Lightbulb, Link2, Lock, LockKeyhole, Mail, MapPin, MessageSquare, Microscope, Moon,
  Package, Pencil, Pill, Rocket, Save, Search, ShieldAlert, Siren, Stethoscope, Sun, Target, Trash2,
  TrendingDown, TrendingUp, ArrowRight, TriangleAlert, Trophy, Upload, User, Users, Zap, Droplet, Bug,
  Wind, Receipt, RefreshCw, Shuffle, Hourglass, Pause, Square, Type, Scissors, Map, TrafficCone, Plus,
  Minus, type LucideIcon,
} from "lucide-react";

/** One icon family for the whole app (replaces emoji-as-icons). */
const ICONS = {
  activity: Activity, alert: TriangleAlert, "alert-circle": CircleAlert, arrow: ArrowRight, bell: Bell,
  bot: Bot, brain: Brain, building: Building2, calendar: CalendarDays, chart: ChartColumn,
  "chart-line": ChartNoAxesCombined, check: CircleCheck, clipboard: ClipboardList, clock: Clock,
  dna: Dna, doc: FileText, flask: FlaskConical, folder: FolderOpen, globe: Globe, hospital: Hospital,
  inbox: Inbox, info: Info, idea: Lightbulb, link: Link2, lock: Lock, "lock-key": LockKeyhole,
  mail: Mail, pin: MapPin, message: MessageSquare, microscope: Microscope, moon: Moon, package: Package,
  edit: Pencil, pill: Pill, rocket: Rocket, save: Save, search: Search, shield: ShieldAlert,
  siren: Siren, stethoscope: Stethoscope, sun: Sun, target: Target, trash: Trash2,
  "trend-down": TrendingDown, "trend-up": TrendingUp, trophy: Trophy, upload: Upload, user: User,
  users: Users, zap: Zap, blood: Droplet, virus: Bug, lungs: Wind, receipt: Receipt, refresh: RefreshCw,
  shuffle: Shuffle, hourglass: Hourglass, pause: Pause, stop: Square, type: Type, scissors: Scissors,
  map: Map, traffic: TrafficCone, x: CircleX, plus: Plus, minus: Minus,
} satisfies Record<string, LucideIcon>;

export type IconName = keyof typeof ICONS;

export function Icon({ name, size = 18, className, ...rest }: { name: IconName | string; size?: number; className?: string; color?: string; strokeWidth?: number }) {
  const Cmp = ICONS[name as IconName] ?? Dna;
  return <Cmp size={size} className={className} aria-hidden="true" {...rest} />;
}
