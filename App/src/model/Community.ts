export type CommunityVisibility = "public" | "private";

export const communityVisibilityOptions = [
  { value: "public", label: "公开社区" },
  { value: "private", label: "私有社区" },
];

export interface Community {
  /**
   * []
   */
  communityId: string;
  /**
   * []
   */
  communityName: string;
  /**
   * []
   */
  communityDescription: string;
  /**
   * []
   */
  communityUrl: string;
  /**
   * []
   */
  communityImageUrl: string;

  visibility?: CommunityVisibility;
  communityTag?: string;
  tags?: string[];
}
