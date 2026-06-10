import { Mic, Square, X } from 'lucide-react';
import { ActionButton } from '../common/ActionButton';

type ManualDiagnosisModalProps = {
  open: boolean;
  draftText: string;
  isListening: boolean;
  speechSupported: boolean;
  submitting: boolean;
  errorMessage?: string | null;
  onClose: () => void;
  onTextChange: (text: string) => void;
  onToggleListening: () => void;
  onSubmit: () => void;
};

export const ManualDiagnosisModal = ({
  open,
  draftText,
  isListening,
  speechSupported,
  submitting,
  errorMessage,
  onClose,
  onTextChange,
  onToggleListening,
  onSubmit,
}: ManualDiagnosisModalProps) => {
  if (!open) {
    return null;
  }

  return (
    <div className="absolute inset-0 z-40 overflow-y-auto bg-black/55 px-6 py-8 backdrop-blur-md">
      <div className="mx-auto w-[min(900px,100%)] rounded-[32px] border border-white/10 bg-[#0b0d11]/95 p-7 shadow-[0_24px_80px_rgba(0,0,0,0.45)]">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">
              Manual Diagnosis
            </p>
            <h2 className="mt-3 font-display text-3xl text-zinc-50">
              느낀 증상을 입력해 주세요
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="flex h-14 w-14 items-center justify-center rounded-full border border-white/10 bg-white/[0.04] text-zinc-100 transition hover:bg-white/[0.08] disabled:cursor-not-allowed disabled:opacity-40"
            aria-label="닫기"
          >
            <X size={22} />
          </button>
        </div>

        <div className="mt-6 rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
          <div className="flex items-center justify-between gap-3">
            <p className="text-sm text-zinc-100">증상 입력</p>
            <div className="flex items-center gap-3">
              <p className="text-xs text-zinc-500">
                {speechSupported
                  ? isListening
                    ? '음성 입력 중'
                    : '음성 입력 가능'
                  : '음성 입력 미지원'}
              </p>
              <button
                type="button"
                onClick={onToggleListening}
                disabled={!speechSupported || submitting}
                className="flex h-12 w-12 items-center justify-center rounded-full border border-white/10 bg-white/[0.04] text-zinc-100 transition hover:bg-white/[0.08] disabled:cursor-not-allowed disabled:opacity-40"
                aria-label={isListening ? '음성 입력 중지' : '음성 입력 시작'}
              >
                {isListening ? <Square size={18} /> : <Mic size={18} />}
              </button>
            </div>
          </div>

          <textarea
            value={draftText}
            onChange={(event) => onTextChange(event.target.value)}
            className="mt-4 h-56 w-full resize-none rounded-[20px] border border-white/10 bg-black/20 px-4 py-4 text-sm leading-7 text-zinc-100 outline-none placeholder:text-zinc-500"
            placeholder={`예시:
- 주행 중 타는 냄새가 납니다.
- 가속할 때 엔진에서 진동이 심합니다.
- 열이 오르는 냄새가 납니다.`}
            disabled={submitting}
          />

          <div className="mt-3 flex items-center justify-between gap-4 text-xs text-zinc-500">
            <p>
              {speechSupported
                ? '텍스트 입력과 음성 입력을 함께 사용할 수 있습니다. 마이크 버튼을 누르면 음성 내용이 입력창에 반영됩니다.'
                : '현재 브라우저에서는 음성 입력을 지원하지 않습니다. 텍스트 입력만 사용할 수 있습니다.'}
            </p>
            <p>{draftText.trim().length}자</p>
          </div>

          {errorMessage ? (
            <p className="mt-4 rounded-2xl border border-red-400/25 bg-red-500/10 px-4 py-3 text-sm leading-6 text-red-100">
              {errorMessage}
            </p>
          ) : null}
        </div>

        <div className="mt-6 grid grid-cols-2 gap-3">
          <ActionButton
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
          >
            취소
          </ActionButton>
          <ActionButton
            onClick={onSubmit}
            loading={submitting}
            disabled={draftText.trim().length === 0}
          >
            진단 시작
          </ActionButton>
        </div>
      </div>
    </div>
  );
};
