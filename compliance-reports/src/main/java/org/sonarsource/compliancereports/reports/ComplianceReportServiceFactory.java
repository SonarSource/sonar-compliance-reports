/*
 * Compliance Reports
 * Copyright (C) 2022-2026 SonarSource Sàrl
 * mailto:info AT sonarsource DOT com
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package org.sonarsource.compliancereports.reports;

import jakarta.inject.Singleton;
import org.sonarsource.compliancereports.dao.ActiveRuleDao;
import org.sonarsource.compliancereports.dao.AggregationType;
import org.sonarsource.compliancereports.dao.IssueStatsByRuleKeyDao;
import org.sonarsource.compliancereports.reports.ComplianceReportService.IssueStatsSnapshot;

@Singleton
public class ComplianceReportServiceFactory {

  private final IssueStatsByRuleKeyDao issueStatsByRuleKeyDao;
  private final ActiveRuleDao activeRuleDao;
  private final MetadataRules metadataRules;

  public ComplianceReportServiceFactory(IssueStatsByRuleKeyDao issueStatsByRuleKeyDao, ActiveRuleDao activeRuleDao, MetadataRules metadataRules) {
    this.issueStatsByRuleKeyDao = issueStatsByRuleKeyDao;
    this.activeRuleDao = activeRuleDao;
    this.metadataRules = metadataRules;
  }

  /**
   * Loads the issue stats of the given aggregation once and returns a service that answers {@link ComplianceReportService#getComplianceReport}
   * for that aggregation from the loaded stats instead of querying them again. Meant for callers that build several reports for the same
   * aggregation, e.g. one per security standard. Other aggregations are still read from the DAO. The snapshot is not refreshed, so
   * the returned service should be short-lived.
   */
  public ComplianceReportService createComplianceReportService(String aggregationId, AggregationType aggregationType) {
    var stats = issueStatsByRuleKeyDao.getIssueStats(aggregationId, aggregationType);
    return new ComplianceReportService(issueStatsByRuleKeyDao, activeRuleDao, metadataRules, new IssueStatsSnapshot(aggregationId, aggregationType, stats));
  }
}
