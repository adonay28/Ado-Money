import type { ReactNode, SVGProps } from "react";

type IconProps = Omit<SVGProps<SVGSVGElement>, "children">;

function createIcon(paths: ReactNode) {
  return function Icon(props: IconProps) {
    return (
      <svg
        className="icon"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
        aria-hidden="true"
        {...props}
      >
        {paths}
      </svg>
    );
  };
}

export const MenuIcon = createIcon(<path d="M4 6h16M4 12h16M4 18h16" />);
export const CloseIcon = createIcon(<path d="M6 6l12 12M18 6 6 18" />);
export const PlusIcon = createIcon(<path d="M12 5v14M5 12h14" />);
export const CheckIcon = createIcon(<path d="m5 12.5 4.5 4.5L19 7.5" />);
export const ChevronLeftIcon = createIcon(<path d="m14.5 6-6 6 6 6" />);
export const ChevronRightIcon = createIcon(<path d="m9.5 6 6 6-6 6" />);
export const ArrowUpIcon = createIcon(<path d="M12 19V5M6 11l6-6 6 6" />);
export const ArrowDownIcon = createIcon(<path d="M12 5v14M6 13l6 6 6-6" />);
export const IncomeIcon = createIcon(<path d="M17 7 7 17M7 9v8h8" />);
export const ExpenseIcon = createIcon(<path d="M7 17 17 7M9 7h8v8" />);
export const RepeatIcon = createIcon(
  <path d="M17 3l3 3-3 3M4 11V9a3 3 0 0 1 3-3h13M7 21l-3-3 3-3M20 13v2a3 3 0 0 1-3 3H4" />,
);
export const PencilIcon = createIcon(
  <path d="M16.5 4.5a2.1 2.1 0 0 1 3 3L8.5 18.5 4 20l1.5-4.5ZM14.5 6.5l3 3" />,
);
export const TrashIcon = createIcon(
  <path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5" />,
);
export const MoveIcon = createIcon(<path d="M4 8h15M15 4l4 4-4 4M20 16H5M9 12l-4 4 4 4" />);
export const AlertIcon = createIcon(
  <path d="M12 9v4.5M12 17h.01M10.4 4 2.7 17.5A1.8 1.8 0 0 0 4.3 20h15.4a1.8 1.8 0 0 0 1.6-2.5L13.6 4a1.8 1.8 0 0 0-3.2 0Z" />,
);
export const CalendarIcon = createIcon(
  <path d="M5 5h14a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1ZM4 10h16M8 3v4M16 3v4" />,
);
export const WalletIcon = createIcon(
  <path d="M17 7V5a1 1 0 0 0-1.2-1L5 6.2A1.3 1.3 0 0 0 4 7.5V18a2 2 0 0 0 2 2h13a1 1 0 0 0 1-1V8a1 1 0 0 0-1-1H5M16.5 13.5h.01" />,
);
export const CartIcon = createIcon(
  <path d="M3 4h2.5l2.3 11h10l2.2-8H6.3M9 19.5h.01M17 19.5h.01" />,
);
export const TrendIcon = createIcon(<path d="M4 20V14M10 20v-9M16 20v-7M4 9l5-4 5 3 6-5M16 3h4v4" />);
export const CardIcon = createIcon(
  <path d="M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1ZM3 10h18M7 15h3" />,
);
export const CoinsIcon = createIcon(
  <path d="M9 4a5 5 0 1 0 0 10A5 5 0 0 0 9 4ZM16.5 9.3A5.5 5.5 0 1 1 9.6 17" />,
);
export const SyncIcon = createIcon(
  <path d="M20 11a8 8 0 0 0-14.3-4L4 9M4 4v5h5M4 13a8 8 0 0 0 14.3 4L20 15M20 20v-5h-5" />,
);
export const PhoneIcon = createIcon(
  <path d="M8 3h8a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1ZM11 18h2" />,
);
export const UnlinkIcon = createIcon(
  <path d="M10 7H7a5 5 0 0 0 0 10h3M14 7h3a5 5 0 0 1 3.5 8.5M14 17h1M4 4l16 16" />,
);

export function MoreIcon() {
  return (
    <svg className="icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      <circle cx="12" cy="5" r="1.8" />
      <circle cx="12" cy="12" r="1.8" />
      <circle cx="12" cy="19" r="1.8" />
    </svg>
  );
}

export function GripIcon() {
  return (
    <svg className="icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      {[5, 12, 19].flatMap((y) =>
        [9, 15].map((x) => <circle key={`${x}-${y}`} cx={x} cy={y} r="1.6" />),
      )}
    </svg>
  );
}

export function Logo() {
  return (
    <svg className="logo" viewBox="0 0 64 64" fill="none" strokeWidth="15" aria-hidden="true">
      <path d="M13.5 46.8A23.5 23.5 0 0 1 44 11.8" stroke="#3ccb63" />
      <path d="M50.5 17.2A23.5 23.5 0 0 1 20 52.2" stroke="#157a37" />
    </svg>
  );
}
