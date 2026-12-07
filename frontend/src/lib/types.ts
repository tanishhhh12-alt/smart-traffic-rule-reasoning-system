export type Role = 'USER' | 'ADMIN'
export type Verdict = 'LEGAL' | 'ILLEGAL' | 'CONDITIONAL' | 'UNCERTAIN'
export type Ambiguity = 'LOW' | 'MEDIUM' | 'HIGH'
export type Severity = 'MINOR' | 'MODERATE' | 'SERIOUS'
export type SignCategory = 'MANDATORY' | 'CAUTIONARY' | 'INFORMATORY'
export type ReportType = 'INCORRECT_RULE' | 'OUTDATED_PENALTY' | 'BUG' | 'OTHER'
export type ReportStatus = 'OPEN' | 'IN_REVIEW' | 'RESOLVED' | 'REJECTED'

export interface UserSummary {
  id: number
  name: string
  email: string
  role: Role
  preferredLanguage: string
  active: boolean
  createdAt: string
}

export interface AuthResponse {
  accessToken: string
  tokenType: string
  expiresInSeconds: number
  user: UserSummary
}

export interface Profile {
  id: number
  name: string
  email: string
  role: Role
  preferredLanguage: string
  active: boolean
  createdAt: string
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  last: boolean
}

export interface Rule {
  id: number
  actName: string
  sectionNo: string
  title: string
  description: string
  legalText?: string
  category: string
  jurisdiction: string
  keywords?: string
  exceptions?: string
  sourceUrl?: string
  effectiveFrom?: string
  active: boolean
  createdAt?: string
  updatedAt?: string
}

export interface RuleRef {
  id: number
  actName: string
  sectionNo: string
  title: string
  category: string
  description: string
  legalText?: string
  exceptions?: string
  sourceUrl?: string
  relevanceScore: number
}

export interface Penalty {
  id: number
  violationId: number
  violationName: string
  severity: Severity
  vehicleType: string
  firstOffenceFine: number | null
  repeatOffenceFine: number | null
  imprisonment?: string
  licenceAction?: string
  notes?: string
  ruleSection: string
  ruleTitle: string
}

export interface Sign {
  id: number
  name: string
  category: SignCategory | string
  meaning: string
  imageUrl?: string
  ruleId?: number
  ruleSection?: string
  ruleTitle?: string
}

export interface Violation {
  id: number
  ruleId: number
  ruleSection: string
  ruleTitle: string
  actName: string
  name: string
  description?: string
  severity: Severity
  penalties: Penalty[]
}

export interface ViolationCheck {
  violationId: number
  violationName: string
  severity: Severity
  ruleSection: string
  ruleTitle: string
  actName: string
  vehicleType: string
  offence: string
  fine: number | null
  repeatFine: number | null
  imprisonment?: string
  licenceAction?: string
  notes?: string
  sourceUrl?: string
}

export interface ExtractedFacts {
  vehicleType: string
  signalState: string
  emergencyContext: string
  locationType: string
  actions: string[]
  keywords: string[]
  ambiguity: Ambiguity
  primaryCategory: string
}

export interface ConfidenceBreakdown {
  retrievalStrength: number
  citationValidity: number
  verdictConsistency: number
  ambiguityFactor: number
  ambiguity: Ambiguity
}

export interface ReasoningStep {
  step: number
  fact: string
  rule: string
  condition: string
  inference: string
}

export interface SignView {
  id: number
  name: string
  category: string
  meaning: string
  imageUrl?: string
  ruleId?: number
  ruleSection?: string
}

export interface ReasoningResponse {
  id: number
  scenarioText: string
  facts: ExtractedFacts
  verdict: Verdict
  confidenceScore: number
  confidenceBand: string
  confidenceBreakdown: ConfidenceBreakdown
  applicableRules: RuleRef[]
  reasoningSteps: ReasoningStep[]
  exceptions: string[]
  penalties: Penalty[]
  primaryPenalty: Penalty | null
  correctAction: string
  safetyRecommendations: string[]
  relatedSigns: SignView[]
  modelName: string
  latencyMs: number
  outOfScope: boolean
  llmFallback: boolean
  fallbackNotice?: string
  suggestions: string[]
  disclaimer: string
  createdAt: string
}

export interface HistoryItem {
  id: number
  scenarioText: string
  verdict: Verdict
  confidenceScore: number
  category: string
  vehicleType: string
  modelName: string
  latencyMs: number
  createdAt: string
}

export interface RecognitionResponse {
  sign: Sign
  confidence: number
  method: string
  note: string
}

export interface FeedbackView {
  id: number
  userId: number
  userName: string
  queryId?: number
  scenarioText?: string
  rating: number
  isHelpful?: boolean
  comment?: string
  createdAt: string
}

export interface ReportView {
  id: number
  userId: number
  userName: string
  ruleId?: number
  ruleSection?: string
  ruleTitle?: string
  reportType: ReportType
  description: string
  status: ReportStatus
  adminResponse?: string
  createdAt: string
}

export interface UserAdminView {
  id: number
  name: string
  email: string
  role: Role
  active: boolean
  preferredLanguage: string
  queryCount: number
  createdAt: string
}

export interface AuditLogView {
  id: number
  adminName: string
  action: string
  entity: string
  entityId?: number
  details?: string
  createdAt: string
}

export interface Analytics {
  totalUsers: number
  activeUsers: number
  totalQueries: number
  queriesToday: number
  averageConfidence: number
  openReports: number
  totalRules: number
  totalViolations: number
  totalSigns: number
  feedbackCount: number
  averageRating: number
  verdictCounts: Record<string, number>
  topCategories: { category: string; count: number }[]
  dailyQueries: { date: string; count: number }[]
  lowConfidenceQueries: {
    id: number
    scenario: string
    verdict: Verdict
    confidence: number
    createdAt: string
  }[]
}

export interface ApiErrorBody {
  timestamp?: string
  status?: number
  error?: string
  message?: string
  path?: string
  details?: Record<string, string>
}
