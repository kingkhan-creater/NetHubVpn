"use strict";

function selectEligibleNode(nodes, requiredRegion = null) {
  if (!Array.isArray(nodes)) return null;
  const eligible = nodes.filter((node) => {
    if (!node) return false;
    if (node.revoked === true) return false;
    if (node.consentActive !== true) return false;
    if (node.sharingEnabled !== true) return false;
    if (node.connectionState !== "ONLINE") return false;
    if (node.healthStatus !== "HEALTHY") return false;
    if (typeof node.dailyCapBytes === "number" && node.todayBytes >= node.dailyCapBytes) {
      return false;
    }
    if (requiredRegion && node.region && node.region !== requiredRegion) {
      return false;
    }
    return true;
  });

  if (eligible.length === 0) return null;
  eligible.sort((a, b) => (a.todayBytes || 0) - (b.todayBytes || 0));
  return eligible[0];
}

module.exports = { selectEligibleNode };
