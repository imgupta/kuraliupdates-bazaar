import type { AdminComplaintSuspensionPolicyHistoryEntry, AdminComplaintSuspensionPolicyResponse, AdminOrderIssueResponse, AdminOrderIssueStatusResponse, AdminSellerDocumentMetadata, AdminSellerDocumentScanResponse, AdminSellerDocumentVerificationResponse } from '../apiTypes';
import type { AdminDeliveryConfigurationRequest, AdminDeliveryConfigurationResponse } from '../apiTypes';
import type { AdminAccountAuditEntry, AdminAccountSessionRevocationResponse, AdminAccountStatusResponse, AdminBuyerUpdateResponse, AdminSellerLocationReviewResponse } from '../apiTypes';
import type { AdminAccountDirectoryEntry, AdminDiagnosticsResponse, AdminDatabasePreset, AdminDatabaseQueryResult } from '../apiTypes';
import type { AdminOrderHistoryEntry, AdminOrderNote, AdminOrderNoteCreated, AdminOrderRefund, AdminOrderRefundResult, AdminOrderResponse } from '../apiTypes';
import type { AdminAnalyticsResponse, AdminBuyerResponse, AdminDeliveryAgentResponse, AdminSearchTrendResponse, AdminSellerResponse } from '../apiTypes';
import type { AdminDailyHelpConfigurationResponse, AdminDailyHelpProfessionalResponse, AdminDailyHelpServiceRequest, AdminDailyHelpServiceResponse, AdminReturnPolicyResponse, SellerServiceAreaResponse } from '../apiTypes';
import { API_BASE_URL, adminAuthHeaders } from '../http/apiConfig';

/** Domain-owned API operations; endpoint and fallback behavior retained from the legacy client. */
export const adminApi = {

  async getOrderIssues(status = 'ALL'): Promise<AdminOrderIssueResponse[]> {
    const res = await fetch(`${API_BASE_URL}/admin/payment-destinations/order-issues?status=${encodeURIComponent(status)}`, { headers: adminAuthHeaders(), cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load complaints (HTTP ${res.status})`);
    if (!Array.isArray(data) || data.some(row => !row || typeof row.issueId !== 'string' || !row.issueId.trim()
      || !['OPEN', 'IN_REVIEW', 'RESOLVED', 'CLOSED'].includes(row.status)
      || (status !== 'ALL' && row.status !== status))) {
      throw new Error('Unable to verify complaints for this status.');
    }
    return data;
  },
  async updateOrderIssue(issueId: string, status: AdminOrderIssueStatusResponse['status']): Promise<AdminOrderIssueStatusResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/payment-destinations/order-issues/${encodeURIComponent(issueId)}`, { method: 'PATCH', headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' }, body: JSON.stringify({ status }) });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to update complaint (HTTP ${res.status})`);
    return data;
  },

  async getComplaintSuspensionPolicy(): Promise<AdminComplaintSuspensionPolicyResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/payment-destinations/complaint-suspension-policy`, { headers: adminAuthHeaders(), cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load complaint suspension policy (HTTP ${res.status})`);
    return data;
  },

  async getComplaintSuspensionPolicyHistory(): Promise<AdminComplaintSuspensionPolicyHistoryEntry[]> {
    const res = await fetch(`${API_BASE_URL}/admin/payment-destinations/complaint-suspension-policy/history`, { headers: adminAuthHeaders(), cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load policy history (HTTP ${res.status})`);
    return Array.isArray(data) ? data : [];
  },

  async updateComplaintSuspensionPolicy(threshold: number): Promise<AdminComplaintSuspensionPolicyResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/payment-destinations/complaint-suspension-policy`, {
      method: 'PUT', headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify({ threshold }),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to update complaint suspension policy (HTTP ${res.status})`);
    return data;
  },

  async getSellerDocuments(sellerId: string): Promise<AdminSellerDocumentMetadata[]> {
    const res = await fetch(`${API_BASE_URL}/admin/sellers/${encodeURIComponent(sellerId)}/documents`, { headers: adminAuthHeaders(), cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load seller documents (HTTP ${res.status})`);
    return Array.isArray(data) ? data : [];
  },

  async getSellerDocument(sellerId: string, documentId: string): Promise<Blob> {
    const res = await fetch(`${API_BASE_URL}/admin/sellers/${encodeURIComponent(sellerId)}/documents/${encodeURIComponent(documentId)}`, { headers: adminAuthHeaders(), cache: 'no-store' });
    if (!res.ok) throw new Error(`Unable to download seller document (HTTP ${res.status})`);
    return res.blob();
  },

  async scanSellerDocument(sellerId: string, documentId: string): Promise<AdminSellerDocumentScanResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/sellers/${encodeURIComponent(sellerId)}/documents/${encodeURIComponent(documentId)}/scan`, { method: 'POST', headers: adminAuthHeaders() });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to scan seller document (HTTP ${res.status})`);
    return data;
  },

  async verifySellerDocument(sellerId: string, documentId: string, status: 'VERIFIED' | 'REJECTED', reason?: string): Promise<AdminSellerDocumentVerificationResponse> {
    const params = new URLSearchParams({ status });
    if (reason) params.set('reason', reason);
    const res = await fetch(`${API_BASE_URL}/admin/sellers/${encodeURIComponent(sellerId)}/documents/${encodeURIComponent(documentId)}/verification?${params}`, {
      method: 'POST', headers: adminAuthHeaders(),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to update document verification (HTTP ${res.status})`);
    return data;
  },
  async getSellerServiceArea(): Promise<SellerServiceAreaResponse> {
    const response = await fetch(`${API_BASE_URL}/seller-service-area`, {
      headers: adminAuthHeaders(),
      cache: 'no-store',
    });
    const data = await response.json().catch(() => null);
    if (!response.ok) throw new Error(data?.message || `Unable to load seller service area (HTTP ${response.status})`);
    return data;
  },

  async updateSellerServiceArea(payload: Omit<SellerServiceAreaResponse, 'version' | 'updatedAt'>): Promise<SellerServiceAreaResponse> {
    const response = await fetch(`${API_BASE_URL}/seller-service-area`, {
      method: 'PUT',
      headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    const data = await response.json().catch(() => null);
    if (!response.ok) throw new Error(data?.message || `Unable to save seller service area (HTTP ${response.status})`);
    return data;
  },
  async getReturnPolicies(): Promise<AdminReturnPolicyResponse[]> {
    const res = await fetch(`${API_BASE_URL}/admin/returns/policies`, { headers: adminAuthHeaders(), cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load return policies (HTTP ${res.status})`);
    return Array.isArray(data) ? data : [];
  },

  async updateReturnPolicy(payload: AdminReturnPolicyResponse): Promise<AdminReturnPolicyResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/returns/policies`, {
      method: 'PUT', headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' }, body: JSON.stringify(payload),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to save return policy (HTTP ${res.status})`);
    return data;
  },

  async getAdminDiagnostics(): Promise<AdminDiagnosticsResponse> {
      const res = await fetch(`${API_BASE_URL}/admin/diagnostics`, {
        headers: adminAuthHeaders(),
        cache: 'no-store',
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `HTTP ${res.status}`);
      return data;
    },

  async runDatabasePreset(preset: AdminDatabasePreset, table?: string): Promise<AdminDatabaseQueryResult> {
    const query = new URLSearchParams({ preset });
    if (table) query.set('table', table);
    const res = await fetch(`${API_BASE_URL}/admin/diagnostics?${query.toString()}`, {
      headers: adminAuthHeaders(),
      cache: 'no-store',
    });
    const data = await res.json().catch(() => null);
    if (!res.ok || !data?.queryResult) throw new Error(data?.message || `Database query unavailable (HTTP ${res.status})`);
    return data.queryResult;
  },

  async updateAdminDailyHelpProfessionalAvailability(professionalId: string, status: 'AVAILABLE' | 'OFFLINE' | 'UNAVAILABLE', locality?: string): Promise<AdminDailyHelpProfessionalResponse> {
      const res = await fetch(`${API_BASE_URL}/admin/daily-help/helpers/${encodeURIComponent(professionalId)}/availability`, {
        method: 'POST',
        headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ status, locality }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || data?.error || `Unable to update Daily Help availability (HTTP ${res.status}).`);
      return data;
    },

  async updateAdminDailyHelpProfessionalVerification(professionalId: string, verified: boolean): Promise<AdminDailyHelpProfessionalResponse> {
      const res = await fetch(`${API_BASE_URL}/admin/daily-help/helpers/${encodeURIComponent(professionalId)}/verification?verified=${verified}`, {
        method: 'POST',
        headers: adminAuthHeaders(),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || data?.error || `Unable to update Daily Help verification (HTTP ${res.status}).`);
      return data;
    },

  async getAdminDailyHelpHelpers(): Promise<AdminDailyHelpProfessionalResponse[]> {
      const headers = adminAuthHeaders();
      try {
        const res = await fetch(`${API_BASE_URL}/admin/daily-help/helpers`, { headers });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();
        return Array.isArray(data) ? data : [];
      } catch (err) {
        console.warn('Backend getAdminDailyHelpHelpers failed:', err);
        return [];
      }
    },


  async getDailyHelpConfiguration(): Promise<AdminDailyHelpConfigurationResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/daily-help/configuration`, { headers: adminAuthHeaders(), cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load Daily Help settings (HTTP ${res.status})`);
    return data;
  },

  async updateDailyHelpConfiguration(payload: AdminDailyHelpConfigurationResponse): Promise<AdminDailyHelpConfigurationResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/daily-help/configuration`, {
      method: 'PUT',
      headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to save Daily Help settings (HTTP ${res.status})`);
    return data;
  },

  async getAdminDailyHelpServices(): Promise<AdminDailyHelpServiceResponse[]> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/daily-help/services`, { headers: adminAuthHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();
        return Array.isArray(data) ? data : [];
      } catch (err) { console.warn('Backend getAdminDailyHelpServices failed:', err); return []; }
    },

  async createAdminDailyHelpService(payload: AdminDailyHelpServiceRequest): Promise<AdminDailyHelpServiceResponse> {
      const res = await fetch(`${API_BASE_URL}/admin/daily-help/services`, {
        method: 'POST',
        headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || data?.error || `Unable to save Daily Help service (HTTP ${res.status})`);
      return data;
    },

  async updateAdminDailyHelpService(serviceId: string, payload: AdminDailyHelpServiceRequest): Promise<AdminDailyHelpServiceResponse> {
      const res = await fetch(`${API_BASE_URL}/admin/daily-help/services/${encodeURIComponent(serviceId)}`, {
        method: 'PUT',
        headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || data?.error || `Unable to update Daily Help service (HTTP ${res.status})`);
      return data;
    },

  async getAdminSellers(): Promise<AdminSellerResponse[]> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/sellers`, { headers: adminAuthHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();
        return Array.isArray(data) ? data : [];
      } catch (err) {
        console.warn('Backend getAdminSellers failed:', err);
        return [];
      }
    },

  async getAdminDeliveryAgents(): Promise<AdminDeliveryAgentResponse[]> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/delivery`, { headers: adminAuthHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();
        return Array.isArray(data) ? data : [];
      } catch (err) {
        console.warn('Backend getAdminDeliveryAgents failed:', err);
        return [];
      }
    },

  async getAdminSearchTrends(): Promise<AdminSearchTrendResponse[]> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/analytics/search-trends`, { headers: adminAuthHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend getAdminSearchTrends failed:', err);
        return [];
      }
    },

  async getAdminAnalytics(): Promise<AdminAnalyticsResponse | null> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/analytics/demand-trends`, { headers: adminAuthHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();
        if (!data || Array.isArray(data) || typeof data !== 'object' ||
            !Array.isArray(data.categories) || !Array.isArray(data.localities)) {
          console.warn('Backend getAdminAnalytics returned an invalid analytics projection');
          return null;
        }
        return data;
      } catch (err) {
        console.warn('Backend getAdminAnalytics failed:', err);
        return null;
      }
    },

  async getPendingSellers(): Promise<AdminSellerResponse[]> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/sellers/pending`, {
          headers: adminAuthHeaders(),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();
        return Array.isArray(data) ? data : [];
      } catch (err) {
        console.warn('Backend getPendingSellers failed:', err);
        return [];
      }
    },

  async updateAdminBuyer(userId: string, payload: { name: string; email: string; phone: string; locality: string; address: string; formattedAddress: string }): Promise<AdminBuyerUpdateResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/buyers/${encodeURIComponent(userId)}`, {
      method: 'PATCH',
      headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to update buyer details (HTTP ${res.status})`);
    return data;
  },

  async getAdminOrders(search = '', status = ''): Promise<AdminOrderResponse[]> {
    const params = new URLSearchParams();
    if (search.trim()) params.set('search', search.trim());
    if (status.trim()) params.set('status', status.trim());
    const res = await fetch(`${API_BASE_URL}/admin/orders?${params.toString()}`, { headers: adminAuthHeaders(), cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load orders (HTTP ${res.status})`);
    return Array.isArray(data) ? data : [];
  },

  async updateAdminOrder(orderId: string, payload: { buyerName: string; buyerPhone: string; buyerEmail: string; deliveryAddress: string; deliveryLocality: string }): Promise<AdminOrderResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}`, { method: 'PATCH', headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to update order (HTTP ${res.status})`);
    return data;
  },

  async cancelAdminOrder(orderId: string, reason: string): Promise<AdminOrderResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}/cancel`, { method: 'POST', headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' }, body: JSON.stringify({ reason }) });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to cancel order (HTTP ${res.status})`);
    return data;
  },

  async getAdminBuyers(): Promise<AdminBuyerResponse[]> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/buyers`, {
          headers: adminAuthHeaders(),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();
        return Array.isArray(data) ? data : [];
      } catch (err) {
        console.warn('Backend getAdminBuyers failed:', err);
        return [];
      }
    },

  async getPendingDeliveryAgents(): Promise<AdminDeliveryAgentResponse[]> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/delivery/pending`, { headers: adminAuthHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend getPendingDeliveryAgents failed:', err);
        return [];
      }
    },

  async approveDeliveryAgent(agentId: string): Promise<boolean> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/delivery/${encodeURIComponent(agentId)}/approve`, { method: 'POST', headers: adminAuthHeaders() });
        return res.ok;
      } catch (err) {
        console.warn('Backend approveDeliveryAgent failed:', err);
        return false;
      }
    },

  async rejectDeliveryAgent(agentId: string): Promise<boolean> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/delivery/${encodeURIComponent(agentId)}/reject`, { method: 'POST', headers: adminAuthHeaders() });
        return res.ok;
      } catch (err) {
        console.warn('Backend rejectDeliveryAgent failed:', err);
        return false;
      }
    },

  async approveSeller(sellerId: string): Promise<boolean> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/sellers/${encodeURIComponent(sellerId)}/approve`, {
          method: 'POST',
          headers: adminAuthHeaders(),
        });
        return res.ok;
      } catch (err) {
        console.warn('Backend approveSeller failed:', err);
        return false;
      }
    },

  async rejectSeller(sellerId: string): Promise<boolean> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/sellers/${encodeURIComponent(sellerId)}/reject`, {
          method: 'POST',
          headers: adminAuthHeaders(),
        });
        return res.ok;
      } catch (err) {
        console.warn('Backend rejectSeller failed:', err);
        return false;
      }
    },
  async getDemandAnalytics(): Promise<AdminAnalyticsResponse | null> {
      try {
        const res = await fetch(`${API_BASE_URL}/admin/analytics/demand-trends`, {
          headers: adminAuthHeaders(),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend getDemandAnalytics failed:', err);
        return null;
      }
    },
  
    /**
     * Place an order into Oracle DB
     */
  async getAdminAccounts(search = ''): Promise<AdminAccountDirectoryEntry[]> {
    const params = new URLSearchParams();
    if (search.trim()) params.set('search', search.trim());
    const res = await fetch(`${API_BASE_URL}/admin/accounts?${params.toString()}`, {
      headers: adminAuthHeaders(),
      cache: 'no-store',
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load account directory (HTTP ${res.status})`);
    return Array.isArray(data) ? data : [];
  },

  async updateAdminAccountStatus(userId: string, status: 'ACTIVE' | 'SUSPENDED' | 'REVOKED', reason: string): Promise<AdminAccountStatusResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/accounts/${encodeURIComponent(userId)}/status`, {
      method: 'POST',
      headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify({ status, reason }),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to update account status (HTTP ${res.status})`);
    return data;
  },

  async revokeAdminAccountSessions(userId: string): Promise<AdminAccountSessionRevocationResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/accounts/${encodeURIComponent(userId)}/revoke-sessions`, {
      method: 'POST',
      headers: adminAuthHeaders(),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to revoke sessions (HTTP ${res.status})`);
    return data;
  },

  async getAdminAccountAudit(userId: string): Promise<AdminAccountAuditEntry[]> {
    const res = await fetch(`${API_BASE_URL}/admin/accounts/${encodeURIComponent(userId)}/audit`, {
      headers: adminAuthHeaders(),
      cache: 'no-store',
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to load account audit (HTTP ${res.status})`);
    return Array.isArray(data) ? data : [];
  },

  async getDeliveryConfiguration(): Promise<AdminDeliveryConfigurationResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/delivery/configuration`, { headers: adminAuthHeaders(), cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load delivery configuration (HTTP ${res.status})`);
    return data;
  },

  async updateDeliveryConfiguration(payload: AdminDeliveryConfigurationRequest): Promise<AdminDeliveryConfigurationResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/delivery/configuration`, {
      method: 'PUT',
      headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to update delivery configuration (HTTP ${res.status})`);
    return data;
  },

  async verifySellerLocation(sellerId: string, latitude: number, longitude: number, verified: boolean, reason = ''): Promise<AdminSellerLocationReviewResponse> {
    const res = await fetch(`${API_BASE_URL}/admin/sellers/${encodeURIComponent(sellerId)}/location`, {
      method: 'POST',
      headers: { ...adminAuthHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify({ latitude, longitude, verified, reason }),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to save seller location (HTTP ${res.status})`);
    return data;
  },


  async updateAdminOrderItems(orderId: string, items: Array<{itemId:string;quantity:number}>): Promise<AdminOrderResponse> {
    const res=await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}/items`,{method:'PUT',headers:{...adminAuthHeaders(),'Content-Type':'application/json'},body:JSON.stringify({items})});
    const data=await res.json().catch(()=>null); if(!res.ok) throw new Error(data?.message||`Unable to update order items (HTTP ${res.status})`); return data;
  },
  async getAdminOrderHistory(orderId:string):Promise<AdminOrderHistoryEntry[]> {
    const res=await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}/history`,{headers:adminAuthHeaders(),cache:'no-store'});
    const data=await res.json().catch(()=>null); if(!res.ok) throw new Error(data?.message||'Unable to load order history'); return Array.isArray(data)?data:[];
  },
  async getAdminOrderNotes(orderId:string):Promise<AdminOrderNote[]> {
    const res=await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}/notes`,{headers:adminAuthHeaders(),cache:'no-store'});
    const data=await res.json().catch(()=>null); if(!res.ok) throw new Error(data?.message||'Unable to load internal notes'); return Array.isArray(data)?data:[];
  },
  async addAdminOrderNote(orderId:string,note:string):Promise<AdminOrderNoteCreated> {
    const res=await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}/notes`,{method:'POST',headers:{...adminAuthHeaders(),'Content-Type':'application/json'},body:JSON.stringify({note})});
    const data=await res.json().catch(()=>null); if(!res.ok) throw new Error(data?.message||'Unable to save internal note'); return data;
  },
  async getAdminOrderRefunds(orderId:string):Promise<AdminOrderRefund[]> {
    const res=await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}/refunds`,{headers:adminAuthHeaders(),cache:'no-store'});
    const data=await res.json().catch(()=>null); if(!res.ok) throw new Error(data?.message||'Unable to load refunds'); return Array.isArray(data)?data:[];
  },
  async requestAdminOrderRefund(orderId:string,amount:string,reason:string,commissionRefundBasis:string):Promise<AdminOrderRefundResult> {
    const res=await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}/refunds`,{method:'POST',headers:{...adminAuthHeaders(),'Content-Type':'application/json'},body:JSON.stringify({amount,reason,commissionRefundBasis})});
    const data=await res.json().catch(()=>null); if(!res.ok) throw new Error(data?.message||'Unable to request refund'); return data;
  },
  async markAdminOrderRefundProcessed(orderId:string,refundId:string,transactionReference:string):Promise<AdminOrderRefundResult> {
    const res=await fetch(`${API_BASE_URL}/admin/orders/${encodeURIComponent(orderId)}/refunds/${encodeURIComponent(refundId)}/processed`,{method:'POST',headers:{...adminAuthHeaders(),'Content-Type':'application/json'},body:JSON.stringify({transactionReference})});
    const data=await res.json().catch(()=>null); if(!res.ok) throw new Error(data?.message||'Unable to mark refund processed'); return data;
  },

};