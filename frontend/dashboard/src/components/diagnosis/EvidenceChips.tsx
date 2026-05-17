type EvidenceChipsProps = {
  tags: string[];
};

export const EvidenceChips = ({ tags }: EvidenceChipsProps) => (
  <div className="flex flex-wrap gap-3">
    {tags.map((tag) => (
      <span
        key={tag}
        className="rounded-full border border-amber-100/15 bg-amber-100/8 px-4 py-2 text-sm text-amber-50"
      >
        {tag}
      </span>
    ))}
  </div>
);
