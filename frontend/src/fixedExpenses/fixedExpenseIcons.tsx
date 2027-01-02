import type { ReactElement } from "react";
import type { FixedExpenseIconName } from "../api";
import { categoryIcons } from "../categories/categoryIcons";
import { RepeatIcon, WifiIcon } from "../ui/icons";

export const fixedExpenseIcons: Record<FixedExpenseIconName, { label: string; icon: ReactElement }> = {
  REPEAT: { label: "Gasto fijo", icon: <RepeatIcon /> },
  HOME: { label: "Casa", icon: categoryIcons.HOME.icon },
  SERVICES: { label: "Energía", icon: categoryIcons.SERVICES.icon },
  INTERNET: { label: "Internet", icon: <WifiIcon /> },
  PHONE: { label: "Teléfono", icon: categoryIcons.PHONE.icon },
  WORK: { label: categoryIcons.WORK.label, icon: categoryIcons.WORK.icon },
  FOOD: { label: categoryIcons.FOOD.label, icon: categoryIcons.FOOD.icon },
  TRANSPORT: { label: categoryIcons.TRANSPORT.label, icon: categoryIcons.TRANSPORT.icon },
  ENTERTAINMENT: { label: categoryIcons.ENTERTAINMENT.label, icon: categoryIcons.ENTERTAINMENT.icon },
  HEALTH: { label: categoryIcons.HEALTH.label, icon: categoryIcons.HEALTH.icon },
  EDUCATION: { label: categoryIcons.EDUCATION.label, icon: categoryIcons.EDUCATION.icon },
  SHOPPING: { label: categoryIcons.SHOPPING.label, icon: categoryIcons.SHOPPING.icon },
  TRAVEL: { label: categoryIcons.TRAVEL.label, icon: categoryIcons.TRAVEL.icon },
  GIFT: { label: categoryIcons.GIFT.label, icon: categoryIcons.GIFT.icon },
  PET: { label: categoryIcons.PET.label, icon: categoryIcons.PET.icon },
  SAVINGS: { label: categoryIcons.SAVINGS.label, icon: categoryIcons.SAVINGS.icon },
  TAG: { label: categoryIcons.TAG.label, icon: categoryIcons.TAG.icon },
  OTHER: { label: categoryIcons.OTHER.label, icon: categoryIcons.OTHER.icon },
};

export const defaultFixedExpenseIcon: FixedExpenseIconName = "REPEAT";

export function fixedExpenseIcon(icon: FixedExpenseIconName | null | undefined) {
  return fixedExpenseIcons[icon ?? defaultFixedExpenseIcon] ?? fixedExpenseIcons.REPEAT;
}
