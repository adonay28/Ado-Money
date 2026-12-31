import type { ReactNode } from "react";
import { AlertIcon } from "./icons";

interface EmptyStateProps {
  icon: ReactNode;
  title: string;
  children: ReactNode;
  action?: ReactNode;
}

export function EmptyState({ icon, title, children, action }: EmptyStateProps) {
  return (
    <div className="state">
      <span className="state-icon">{icon}</span>
      <p className="state-title">{title}</p>
      <p>{children}</p>
      {action}
    </div>
  );
}

interface ErrorStateProps {
  title: string;
  message: string;
  onRetry: () => void;
}

export function ErrorState({ title, message, onRetry }: ErrorStateProps) {
  return (
    <div className="state error" role="alert">
      <span className="state-icon">
        <AlertIcon />
      </span>
      <p className="state-title">{title}</p>
      <p>{message}</p>
      <button className="button secondary" type="button" onClick={onRetry}>
        Reintentar
      </button>
    </div>
  );
}

interface SkeletonProps {
  label: string;
  rows?: number;
}

export function Skeleton({ label, rows = 4 }: SkeletonProps) {
  return (
    <div className="skeleton" role="status">
      <span className="sr-only">{label}</span>
      {Array.from({ length: rows }, (_, index) => (
        <span key={index} className="skeleton-row" aria-hidden="true" />
      ))}
    </div>
  );
}
