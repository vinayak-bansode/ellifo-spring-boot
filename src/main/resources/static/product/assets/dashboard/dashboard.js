(() => {
  document.querySelectorAll(".fee-bar-chart").forEach((chart) => {
    const bars = [...chart.querySelectorAll(".fee-bar")];
    const values = bars.map((bar) => Number(bar.dataset.value) || 0);
    const maximum = Math.max(...values, 0);
    bars.forEach((bar, index) => {
      const height =
        maximum > 0 ? Math.max(2, (values[index] / maximum) * 100) : 2;
      bar.style.height = `${height}%`;
    });
  });

  const refresh = document.querySelector("[data-dashboard-refresh]");
  if (!refresh) return;
  refresh.addEventListener("click", () => {
    refresh.disabled = true;
    refresh.textContent = "Refreshing…";
    window.location.reload();
  });
})();
