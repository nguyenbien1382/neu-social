import { Link as RouterLink } from 'react-router-dom';
import { Avatar, Box, CardHeader, Link, Typography } from '@mui/material';
import RelativeTime from '../ui/RelativeTime';
import { POST_VISIBILITY } from '../../utils/format';
import { AuthorAvatar, AuthorLink } from './Author';

/**
 * Header of a post, used by PostCard and by the original inside a share.
 * A group post leads with the group (its picture, the author as a small circle on it); other posts lead with the author.
 */
export default function PostHeader({ post, hideGroup = false, action }) {
  const isShare = post.postType === 'SHARE';
  const groupStyle = Boolean(post.group) && !hideGroup;   // not on that group's own page, where the group is obvious

  return (
    <CardHeader
      avatar={groupStyle ? (
        <Box sx={{ position: 'relative', width: 40, height: 40 }}>
          <Avatar component={RouterLink} to={`/groups/${post.group.id}`} variant="rounded"
                  src={post.group.avatarUrl ?? undefined} alt="" aria-label={`Nhóm ${post.group.name}`}
                  sx={{ width: 40, height: 40, textDecoration: 'none' }}>
            {post.group.name?.[0]}
          </Avatar>
          <AuthorAvatar author={post.author} anonymous={post.anonymous}
                        sx={{ position: 'absolute', right: -6, bottom: -6, width: 22, height: 22, fontSize: 12,
                              border: 2, borderColor: 'background.paper' }} />
        </Box>
      ) : (
        <AuthorAvatar author={post.author} anonymous={post.anonymous} />
      )}
      title={groupStyle ? (
        <Link component={RouterLink} to={`/groups/${post.group.id}`} color="inherit" underline="hover" sx={{ fontWeight: 600 }}>
          {post.group.name}
        </Link>
      ) : (
        <>
          <AuthorLink author={post.author} anonymous={post.anonymous} sx={{ fontWeight: 600 }} />
          {isShare && <Typography component="span" color="text.secondary"> đã chia sẻ một bài viết</Typography>}
        </>
      )}
      subheader={
        <>
          {groupStyle && (
            <>
              <AuthorLink author={post.author} anonymous={post.anonymous} />
              {isShare && ' đã chia sẻ một bài viết'}
              {' · '}
            </>
          )}
          <Link component={RouterLink} to={`/posts/${post.id}`} color="inherit" underline="hover">
            <RelativeTime value={post.createdAt} />
          </Link>
          {' · '}
          {post.group
            ? (post.group.privacy === 'PUBLIC' ? 'Nhóm công khai' : 'Nhóm riêng tư')
            : POST_VISIBILITY[post.visibility]}
          {post.updatedAt && ' · đã chỉnh sửa'}
          {post.mine && post.anonymous && ' · bạn đăng ẩn danh'}
        </>
      }
      action={action}
    />
  );
}
