export default function Strip() {
  return (
    <div className="relative py-14 text-center overflow-hidden"
      style={{ background: "linear-gradient(135deg, rgba(255,0,51,0.06) 0%, rgba(255,0,128,0.08) 100%)" }}>
      <div className="tube-h-red absolute top-0 left-0 right-0" />
      <div className="tube-h-pink absolute bottom-0 left-0 right-0" />
      <p className="text-2xl font-black neon-pink mb-2">Your Career. Your Terms.</p>
      <p className="text-white/50 text-base">Join a professional studio built for ambitious women</p>
    </div>
  );
}
