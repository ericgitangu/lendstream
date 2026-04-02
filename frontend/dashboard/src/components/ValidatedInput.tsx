import { useState, useCallback } from 'react';
import { AlertCircle } from 'lucide-react';

interface ValidatedInputProps {
  label: string;
  value: string;
  onChange: (value: string) => void;
  validate?: (value: string) => string | null;
  placeholder?: string;
  hint?: string;
  type?: 'text' | 'number';
  disabled?: boolean;
  className?: string;
}

export default function ValidatedInput({
  label,
  value,
  onChange,
  validate,
  placeholder,
  hint,
  type = 'text',
  disabled,
  className = '',
}: ValidatedInputProps) {
  const [error, setError] = useState<string | null>(null);
  const [touched, setTouched] = useState(false);

  const handleChange = useCallback(
    (raw: string) => {
      onChange(raw);
      if (touched && validate) {
        setError(validate(raw));
      }
    },
    [onChange, validate, touched],
  );

  const handleBlur = useCallback(() => {
    setTouched(true);
    if (validate) {
      setError(validate(value));
    }
  }, [validate, value]);

  const hasError = touched && error;

  return (
    <div className={className}>
      <label className="block text-sm font-medium mb-1.5">{label}</label>
      <div className="relative">
        <input
          type={type}
          inputMode={type === 'number' ? 'decimal' : undefined}
          value={value}
          onChange={(e) => handleChange(e.target.value)}
          onBlur={handleBlur}
          placeholder={placeholder}
          disabled={disabled}
          className={`input-field pr-10 transition-colors ${
            hasError
              ? 'border-red-400 dark:border-red-500 focus:ring-red-400/40 focus:border-red-400'
              : ''
          }`}
        />
        {hasError && (
          <div className="absolute right-3 top-1/2 -translate-y-1/2 text-red-400">
            <AlertCircle size={16} />
          </div>
        )}
      </div>
      {hasError ? (
        <p className="text-xs text-red-500 dark:text-red-400 mt-1 animate-fade-in">{error}</p>
      ) : hint ? (
        <p className="text-xs text-gray-400 mt-1">{hint}</p>
      ) : null}
    </div>
  );
}
